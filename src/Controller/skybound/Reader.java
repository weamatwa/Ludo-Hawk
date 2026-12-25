package Controller.skybound;

import Model.Question;
import View.skybound.app.Ui;
import javafx.application.Platform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.function.Consumer;

/**
 * Reads questions and chat aloud with the voices of Windows, through one small helper process that starts with the first
 * text. The text goes in as data on its input, never as part of a command. A question is read at once; chat waits until
 * the voice is free. Without a voice for the text's language it says so once, instead of staying silent for no visible
 * reason.
 * <p>
 * Windows has two kinds of voices. The newer kind, which is the only one for Hebrew and Arabic, can't be used directly
 * by the older speech library; it writes a sound file, which waits in the same line as everything else.
 */
final class Reader {

    private static final String SCRIPT = String.join("\n",
            "Add-Type -AssemblyName System.Speech",
            "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer",
            "$n = $null; $new = @(); $files = @{}; $q = $null; $i = 0",
            "try {",
            "  Add-Type -AssemblyName System.Runtime.WindowsRuntime",
            "  [void][Windows.Media.SpeechSynthesis.SpeechSynthesizer,Windows.Media.SpeechSynthesis,"
                    + "ContentType=WindowsRuntime]",
            "  $n = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer",
            "  $new = @([Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices)",
            "  $wait = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' "
                    + "-and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq "
                    + "'IAsyncOperation`1' } | Select-Object -First 1)"
                    + ".MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream])",
            "} catch { $new = @() }",
            "while (($l = [Console]::In.ReadLine()) -ne $null) {",
            "  foreach ($k in @($files.Keys)) { if ($files[$k].IsCompleted) {",
            "    Remove-Item $k -ErrorAction SilentlyContinue; $files.Remove($k) } }",
            "  $p = $l.Split(' ')",
            "  if ($p[0] -eq 'HUSH') { if ($q) { $s.SpeakAsyncCancel($q) }; continue }",
            "  if ($p[0] -ne 'CHAT') { $s.SpeakAsyncCancelAll() }",
            "  if ($p[0] -eq 'QUIET') { continue }",
            "  $t = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($p[2]))",
            "  $b = New-Object System.Speech.Synthesis.PromptBuilder",
            "  $f = $null",
            "  $v = $s.GetInstalledVoices() | Where-Object { $_.Enabled -and "
                    + "$_.VoiceInfo.Culture.TwoLetterISOLanguageName -eq $p[1] } | Select-Object -First 1",
            "  $w = $new | Where-Object { $_.Language.StartsWith($p[1]) } | Select-Object -First 1",
            "  try {",
            "    if ($v) { $b.StartVoice($v.VoiceInfo.Name); $b.AppendText($t); $b.EndVoice() }",
            "    elseif ($w) {",
            "      $n.Voice = $w",
            "      $r = $wait.Invoke($null, @($n.SynthesizeTextToStreamAsync($t))).Result",
            "      $i++; $f = Join-Path ([IO.Path]::GetTempPath()) ('skybound-voice-' + $PID + '-' + $i + '.wav')",
            "      $o = [IO.File]::Create($f)",
            "      [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($r).CopyTo($o); $o.Close()",
            "      $b.AppendAudio($f)",
            "    }",
            "    else { [Console]::Out.WriteLine('NOVOICE ' + $p[1]); continue }",
            "    $a = $s.SpeakAsync($b)",
            "    if ($f) { $files[$f] = $a }",
            "    if ($p[0] -eq 'ASK') { $q = $a }",
            "  } catch { }",
            "}",
            "$s.SpeakAsyncCancelAll(); $s.Dispose()",
            "foreach ($k in $files.Keys) { Remove-Item $k -ErrorAction SilentlyContinue }");

    private final Consumer<String> noVoice;
    private Process process;
    private final java.util.Set<String> told = new java.util.HashSet<>();

    /** @param noVoice hears once, on the screen's thread, for each language ("he", "ar" or "en") Windows has no voice for */
    Reader(Consumer<String> noVoice) {
        this.noVoice = noVoice;
    }

    static boolean isPossible() {
        return System.getProperty("os.name", "").startsWith("Windows");
    }

    void read(Question q) {
        send(asking(q));
    }

    /** The helper's line for a question: the text with its numbered answers. */
    static String asking(Question q) {
        StringBuilder text = new StringBuilder(q.text());
        for (int i = 0; i < q.answers().size(); i++) {
            text.append(". ").append(i + 1).append(": ").append(q.answers().get(i));
        }
        return line("ASK", Ui.languageOf(q.text()), text.toString());
    }

    /** Reads out what {@code name} wrote, after whatever is being read now; without a name just the text. */
    void say(String name, String text) {
        send(saying(name, text));
    }

    static String saying(String name, String text) {
        return line("CHAT", Ui.languageOf(text), name == null ? text : name + ". " + text);
    }

    /** In Base64 the text stays on one line and can't be taken for a command. */
    private static String line(String what, String language, String text) {
        return what + " " + language + " "
                + Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /** Stops the question in the middle of a word; chat goes on. */
    void hush() {
        if (process != null) {
            send("HUSH");
        }
    }

    /** Stops everything that is being read or waits. */
    void hushChat() {
        if (process != null) {
            send("QUIET");
        }
    }

    private void send(String line) {
        if (!isPossible()) {
            return;
        }
        try {
            if (process == null || !process.isAlive()) {
                process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", SCRIPT)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                Process p = process;
                Thread t = new Thread(() -> listen(p), "reader");
                t.setDaemon(true);
                t.start();
            }
            process.getOutputStream().write((line + "\n").getBytes(StandardCharsets.US_ASCII));
            process.getOutputStream().flush();
        } catch (IOException e) {
            process = null; // the game goes on without a voice
        }
    }

    private void listen(Process p) {
        try (BufferedReader in = p.inputReader(StandardCharsets.US_ASCII)) {
            for (String s = in.readLine(); s != null; s = in.readLine()) {
                if (s.startsWith("NOVOICE ")) {
                    String language = s.substring(8);
                    Platform.runLater(() -> {
                        if (told.add(language)) {
                            noVoice.accept(language);
                        }
                    });
                }
            }
        } catch (IOException ignored) {
            // the helper has ended
        }
    }

    void close() {
        if (process != null) {
            try {
                process.getOutputStream().close(); // the helper tidies up and ends by itself
            } catch (IOException e) {
                process.destroy();
            }
            process = null;
        }
    }
}
