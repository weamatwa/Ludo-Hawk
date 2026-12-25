package Controller.skybound;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;

/** Another program, like a cloud drive or a virus scanner, may hold a file for a moment: tries for 1/4 second. */
final class HeldFile {

    interface Work<T> {
        T run() throws IOException;
    }

    private HeldFile() {
    }

    static <T> T patiently(Work<T> work) throws IOException {
        for (int i = 0; ; i++) {
            try {
                return work.run();
            } catch (CharacterCodingException e) {
                throw e; // the file is damaged: waiting doesn't help
            } catch (IOException e) {
                if (i == 5) {
                    throw e;
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException stop) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
