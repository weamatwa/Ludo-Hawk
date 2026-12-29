package View.skybound.app;

/** The words of {@link Words}: English | Hebrew | Arabic, one text on a line. */
final class WordList {

    private WordList() {
    }

    static String[] parts() {
        return new String[]{SCREENS, STORE, ACCOUNTS, GAME, HELP};
    }

    private static final String SCREENS = """
Play|משחק|العب
with friends or against the computer|עם חברים או נגד המחשב|مع الأصدقاء أو ضد الحاسوب
Continue|המשך|متابعة
your saved game|המשחק השמור שלך|لعبتك المحفوظة
Watch a Game|צפייה במשחק|شاهد لعبة
four computer players, you only watch|ארבעה שחקני מחשב, אתם רק צופים|أربعة لاعبين حاسوبيين، وأنت تشاهد فقط
Practice|תרגול|تدريب
answer again the questions you got wrong|לענות שוב על שאלות שטעיתם בהן|أجب مجددًا عن الأسئلة التي أخطأت فيها
Exit Game|יציאה|خروج
How to Play|איך משחקים|كيف تلعب
Progress|התקדמות|التقدّم
History|היסטוריה|السجل
Settings|הגדרות|الإعدادات
Questions|שאלות|الأسئلة
Credits|קרדיטים|عن اللعبة
What each player knows by course topic, and the trophies|מה כל שחקן יודע לפי נושא בקורס, והגביעים|ما يعرفه كل لاعب حسب موضوع المساق، والكؤوس
Add, change or delete questions (for the administrator)|הוספה, שינוי ומחיקה של שאלות (למנהל)|إضافة الأسئلة وتعديلها وحذفها (للمدير)
New Game|משחק חדש|لعبة جديدة
Classic|קלאסי|كلاسيكي
2v2|2 נגד 2|2 ضد 2
Ranked|מדורג|مصنّف
Ranked Solo|מדורג יחיד|مصنّف فردي
Ranked Duo|מדורג זוגי|مصنّف ثنائي
Solo|יחיד|فردي
Duo|זוג|ثنائي
Kind|סוג|النوع
Lobby|לובי|الردهة
{} lobby|לובי {1}|ردهة {1}
# s a turn|{1} שניות לתור|{1} ثانية للدور
Computer|מחשב|الحاسوب
as strong as the lobby|חזק כמו הלובי|بقوة الردهة
the computer|המחשב|الحاسوب
Win to climb the leagues, lose and you fall. No extra help for anyone.|ניצחון מעלה בליגות, הפסד מוריד. לאף אחד אין עזרה נוספת.|الفوز يرفعك في الدوريات والخسارة تُنزلك. لا مساعدة إضافية لأحد.
Duo is for two players, or for two against two|זוג מתאים לשני שחקנים, או לשניים נגד שניים|الثنائي للاعبَين، أو لاثنين ضد اثنين
Duo is for two players, or for two against two.|זוג מתאים לשני שחקנים, או לשניים נגד שניים.|الثنائي للاعبَين، أو لاثنين ضد اثنين.
Leaving a ranked game counts as a loss.|יציאה ממשחק מדורג נחשבת הפסד.|مغادرة لعبة مصنّفة تُحسب خسارة.
A ranked game that isn't finished counts as a loss.|משחק מדורג שלא הסתיים נחשב הפסד.|اللعبة المصنّفة التي لم تنتهِ تُحسب خسارة.
Save this game to finish it later. Leaving without saving, or starting another ranked game instead, counts as a loss.|אפשר לשמור ולסיים אחר כך. יציאה בלי לשמור, או התחלת משחק מדורג אחר במקומו, נחשבת הפסד.|احفظ اللعبة لتنهيها لاحقًا. المغادرة دون حفظ، أو بدء لعبة مصنّفة أخرى بدلًا منها، تُحسب خسارة.
Knockout|נוקאאוט|إقصاء
Quick|מהיר|سريع
First to bring all four pieces home wins.|הראשון שמביא את כל ארבעת הכלים הביתה מנצח.|أول من يوصل قطعه الأربع إلى البيت يفوز.
Opposite corners play together. The first team with all eight pieces home wins.|פינות נגדיות משחקות יחד. הקבוצה הראשונה שכל שמונת כליה בבית מנצחת.|الزاويتان المتقابلتان تلعبان معًا. أول فريق يوصل قطعه الثماني يفوز.
The first piece home ends the round, and the player furthest behind is out.|הכלי הראשון שמגיע הביתה מסיים את הסיבוב, והשחקן האחרון יוצא.|أول قطعة تصل البيت تُنهي الجولة، ويخرج اللاعب الأخير.
A short game: the first with two pieces home wins.|משחק קצר: הראשון עם שני כלים בבית מנצח.|لعبة قصيرة: أول من يوصل قطعتين يفوز.
{} against {}|{1} נגד {2}|{1} ضد {2}
against {}|נגד {1}|ضد {1}
Easy|קל|سهل
Medium|בינוני|متوسط
Hard|קשה|صعب
League abilities|יכולות ליגה|قدرات الدوري
Fair game|משחק שווה|لعبة متكافئة
Off: a fair game, nobody has extra help|כבוי: משחק שווה, לאף אחד אין עזרה נוספת|مطفأ: لعبة متكافئة، بلا مساعدة إضافية لأحد
Previous kind of player|סוג השחקן הקודם|نوع اللاعب السابق
Next kind of player|סוג השחקן הבא|نوع اللاعب التالي
Nobody|אף אחד|لا أحد
Person|אדם|شخص
Sparrow|דרור|عصفور
Falcon|בז|صقر
Owl|ינשוף|بومة
Hawk|נץ|باز
The Hawk|הנץ|الباز
beginner|מתחיל|مبتدئ
aggressive|תוקפני|هجومي
careful|זהיר|حذر
strongest|החזק ביותר|الأقوى
Start|התחלה|ابدأ
Back|חזרה|رجوع
{} needs four players.|{1}: צריך ארבעה שחקנים.|{1}: يلزم أربعة لاعبين.
{} needs three players or more.|{1}: צריך שלושה שחקנים או יותר.|{1}: يلزم ثلاثة لاعبين أو أكثر.
{} needs # players|{1}: צריך {2} שחקנים|{1}: يلزم {2} لاعبين
{} needs # players.|{1}: צריך {2} שחקנים.|{1}: يلزم {2} لاعبين.
A game needs 2 to 4 players.|למשחק צריך 2 עד 4 שחקנים.|تحتاج اللعبة إلى لاعبين اثنين حتى أربعة.
Enter a name or nickname.|יש להזין שם או כינוי.|أدخل اسمًا أو لقبًا.
Keep the name to 30 characters or less.|השם יכול להיות עד 30 תווים.|الاسم حتى 30 حرفًا.
Keep the name to 20 characters or less.|השם יכול להיות עד 20 תווים.|الاسم حتى 20 حرفًا.
Another player already has this name.|לשחקן אחר כבר יש שם כזה.|هذا الاسم مأخوذ للاعب آخر.
One player opens a room and tells the others its code. All computers must be on the same Wi-Fi or phone hotspot.|שחקן אחד פותח חדר ומוסר לאחרים את הקוד. כל המחשבים צריכים להיות באותה רשת Wi-Fi או נקודה חמה של טלפון.|يفتح أحد اللاعبين غرفة ويعطي الآخرين رمزها. يجب أن تكون كل الحواسيب على شبكة Wi-Fi واحدة أو نقطة اتصال هاتف واحدة.
New room|חדר חדש|غرفة جديدة
Open a Room|פתיחת חדר|افتح غرفة
Join|הצטרפות|انضم
Your Room|החדר שלך|غرفتك
{}'s Room|החדר של {1}|غرفة {1}
Copy|העתקה|نسخ
computer player|שחקן מחשב|لاعب حاسوبي
Computer players|שחקני מחשב|لاعبون حاسوبيون
Mode|סוג משחק|نوع اللعبة
Level|רמה|المستوى
Empty seats|מקומות ריקים|المقاعد الفارغة
Change teams|החלפת קבוצות|غيّر الفرق
Leave Room|יציאה מהחדר|غادر الغرفة
Waiting for {} to start|מחכים ש{1} יתחיל|بانتظار أن يبدأ {1}
Looking for the room…|מחפש את החדר…|جارٍ البحث عن الغرفة…
A room code has six letters and digits, like K7M-3QX, or nine on the same Wi-Fi.|קוד חדר הוא שש אותיות וספרות, למשל K7M-3QX, או תשע באותה רשת Wi-Fi.|رمز الغرفة ستة أحرف وأرقام، مثل K7M-3QX، أو تسعة على شبكة Wi-Fi نفسها.
No room answers at this code. Check the code, that both computers are on the same Wi-Fi or hotspot, and that Windows allowed the host's game.|אף חדר לא עונה לקוד הזה. בדקו את הקוד, ששני המחשבים באותה רשת, וש-Windows אישר את המשחק אצל המארח.|لا غرفة تجيب على هذا الرمز. تحقق من الرمز، ومن أن الحاسوبين على الشبكة نفسها، ومن أن Windows سمح للعبة المضيف.
The room couldn't be opened: {}|לא ניתן לפתוח את החדר: {1}|تعذّر فتح الغرفة: {1}
That room has another code. Check it with the host.|לחדר הזה יש קוד אחר. בדקו עם המארח.|لهذه الغرفة رمز آخر. تحقق مع المضيف.
The host has another version of the game.|למארח יש גרסה אחרת של המשחק.|لدى المضيف إصدار آخر من اللعبة.
Somebody in the room already has this name.|למישהו בחדר כבר יש שם כזה.|هذا الاسم مستخدم في الغرفة.
The room is full.|החדר מלא.|الغرفة ممتلئة.
This game has already started. To come back, use the name you had in it.|המשחק כבר התחיל. כדי לחזור, השתמשו בשם שהיה לכם בו.|بدأت هذه اللعبة. للعودة استخدم اسمك فيها.
The room didn't accept this name.|החדר לא קיבל את השם הזה.|لم تقبل الغرفة هذا الاسم.
The room is closed.|החדר נסגר.|أُغلقت الغرفة.
The room is closed|החדר נסגר|أُغلقت الغرفة
The host left, or the connection was lost.|המארח עזב, או שהחיבור נותק.|غادر المضيف أو انقطع الاتصال.
The connection is lost|החיבור נותק|انقطع الاتصال
The host left, or the network did. You can try the room again, or finish this game against computer players.|המארח עזב או שהרשת נפלה. אפשר לנסות שוב את החדר, או לסיים את המשחק מול שחקני מחשב.|غادر المضيف أو انقطعت الشبكة. يمكنك تجربة الغرفة مجددًا أو إنهاء اللعبة ضد لاعبين حاسوبيين.
Try Again|לנסות שוב|حاول مجددًا
Finish It Here|לסיים כאן|أكملها هنا
Stay here|להישאר כאן|ابقَ هنا
Not enough players|אין מספיק שחקנים|لا يوجد لاعبون كفاية
You opened this room: when you leave, it closes. The others can finish the game with computer players.|פתחתם את החדר: כשתעזבו הוא ייסגר. האחרים יוכלו לסיים עם שחקני מחשב.|أنت فتحت هذه الغرفة: ستُغلق عند مغادرتك، ويمكن للآخرين الإكمال مع لاعبين حاسوبيين.
The Owl plays for you when you leave. You can come back with the same name and the code {}.|כשתעזבו הינשוף ישחק במקומכם. אפשר לחזור עם אותו שם והקוד {1}.|ستلعب البومة بدلًا منك عند المغادرة. يمكنك العودة بالاسم نفسه والرمز {1}.
Leave the game|לעזוב את המשחק|غادر اللعبة
online|ברשת|عبر الشبكة
with {}|עם {1}|مع {1}
{} left, the Owl plays for them|{1} עזב, הינשוף משחק במקומו|غادر {1}، والبومة تلعب مكانه
{} is back|{1} חזר|عاد {1}
Theme|ערכת צבעים|الألوان
Day|יום|نهار
Night|לילה|ليل
Graphics|גרפיקה|الرسوميات
Low|נמוכה|منخفضة
High|גבוהה|عالية
Board|לוח|اللوح
Flat|שטוח|مسطّح
3D|תלת־ממד|ثلاثي الأبعاد
Full screen|מסך מלא|ملء الشاشة
Game speed|מהירות המשחק|سرعة اللعبة
Reduced motion|פחות תנועה|حركة أقل
Colour-blind marks|סימנים לעיוורי צבעים|علامات لعمى الألوان
High-contrast text|טקסט בניגודיות גבוהה|نص عالي التباين
Interface size|גודל הממשק|حجم الواجهة
Sound|צליל|الصوت
Music|מוזיקה|الموسيقى
Opening flight|טיסת פתיחה|رحلة الافتتاح
Language|שפה|اللغة
Turn clock|שעון תור|مؤقّت الدور
Chat|צ׳אט|الدردشة
Send|שליחה|إرسال
Hide|הסתרה|إخفاء
You|אתם|أنت
Voice on|הקראה פועלת|الصوت مفعّل
Voice off|הקראה כבויה|الصوت متوقف
# new|{1} חדשות|{1} جديدة
Write a message|כתבו הודעה|اكتب رسالة
Everyone in the room sees what you write and can hear it.|כל מי שבחדר רואה מה שכתבתם ויכול לשמוע את זה.|كل من في الغرفة يرى ما تكتبه ويمكنه سماعه.
Whether messages of the others are read aloud on this computer|האם הודעות של האחרים מוקראות במחשב הזה|هل تُقرأ رسائل الآخرين بصوت عالٍ على هذا الحاسوب
Good luck!|בהצלחה!|حظًا موفقًا!
Nice move!|מהלך יפה!|حركة جميلة!
Your turn!|תורך!|دورك!
Well played!|שיחקתם יפה!|لعب رائع!
Read chat aloud|הקראת הצ׳אט|قراءة الدردشة بصوت عالٍ
Read questions aloud|הקראת שאלות|قراءة الأسئلة بصوت عالٍ
First-time tips|טיפים ראשונים|نصائح أولى
Look|מראה|المظهر
Playing|משחק|اللعب
Help|עזרה|المساعدة
Reading and seeing|קריאה וראייה|القراءة والرؤية
# s|{1} שנ׳|{1} ث
Done|סיום|تم
Off|כבוי|مطفأ
On|פועל|مشغّل
OK|אישור|حسنًا
Close|סגירה|إغلاق
Question file|קובץ השאלות|ملف الأسئلة
Question squares may ask nothing in this game.|ייתכן שמשבצות השאלה לא ישאלו דבר במשחק זה.|قد لا تسأل مربعات الأسئلة شيئًا في هذه اللعبة.
Back to menu|חזרה לתפריט|العودة إلى القائمة
Loading the questions…|השאלות נטענות…|جارٍ تحميل الأسئلة…
The questions last saved on this computer are used instead.|במקומן ישמשו השאלות שנשמרו לאחרונה במחשב הזה.|ستُستخدم بدلًا منها آخر أسئلة حُفظت على هذا الحاسوب.
The questions built into the game are used instead.|במקומן ישמשו השאלות המובנות במשחק.|ستُستخدم بدلًا منها الأسئلة المضمّنة في اللعبة.
The questions couldn't be loaded.|לא ניתן לטעון את השאלות.|تعذّر تحميل الأسئلة.
The questions couldn't be loaded: {}.|לא ניתן לטעון את השאלות: {1}.|تعذّر تحميل الأسئلة: {1}.
the online question database can't be reached; check the internet connection|אין גישה למאגר השאלות ברשת; בדקו את החיבור לאינטרנט|تعذّر الوصول إلى قاعدة الأسئلة على الإنترنت؛ تحقّق من الاتصال
the online question database didn't answer in time; check the internet connection|מאגר השאלות ברשת לא ענה בזמן; בדקו את החיבור לאינטרנט|لم تُجب قاعدة الأسئلة على الإنترنت في الوقت المناسب؛ تحقّق من الاتصال
the online question database answered with an error (#)|מאגר השאלות ברשת החזיר שגיאה ({1})|أجابت قاعدة الأسئلة على الإنترنت بخطأ ({1})
The online question database isn't available: {}.|מאגר השאלות ברשת אינו זמין: {1}.|قاعدة الأسئلة على الإنترنت غير متاحة: {1}.
the online question database isn't set up: {} is missing next to the game|המאגר לא הוגדר: הקובץ {1} חסר ליד המשחק|لم يتم إعداد قاعدة الأسئلة: الملف {1} مفقود بجانب اللعبة
There are no questions on this topic now.|אין כרגע שאלות בנושא הזה.|لا أسئلة في هذا الموضوع الآن.
The online question database has no questions, so question squares won't ask any questions in this game.|אין שאלות במאגר ברשת, ולכן משבצות השאלה לא ישאלו דבר במשחק זה.|لا أسئلة في القاعدة على الإنترنت، لذا لن تسأل مربعات الأسئلة شيئًا في هذه اللعبة.
Add questions on the Manage Questions screen.|אפשר להוסיף שאלות במסך ניהול השאלות.|أضف أسئلة من شاشة إدارة الأسئلة.
1 question in the online database couldn't be used, so it was left out of this game.|אי אפשר להשתמש בשאלה אחת מהמאגר ברשת, ולכן היא לא נכללת במשחק זה.|تعذّر استخدام سؤال واحد من القاعدة على الإنترنت، فلم يُدرج في هذه اللعبة.
# questions in the online database couldn't be used, so they were left out of this game.|אי אפשר להשתמש ב־{1} שאלות מהמאגר ברשת, ולכן הן לא נכללות במשחק זה.|تعذّر استخدام {1} من أسئلة القاعدة على الإنترنت، فلم تُدرج في هذه اللعبة.
The other 1 question is used.|השאלה הנותרת בשימוש.|السؤال المتبقي مستخدم.
The other # questions are used.|{1} השאלות האחרות בשימוש.|الأسئلة الأخرى ({1}) مستخدمة.
Can't continue|לא ניתן להמשיך|لا يمكن المتابعة
The saved game couldn't be read: {}|לא ניתן לקרוא את המשחק השמור: {1}|تعذّرت قراءة اللعبة المحفوظة: {1}
Delete it|מחיקה|احذفها
Keep it|לשמור|احتفظ بها
Go to the main menu?|לעבור לתפריט הראשי?|الذهاب إلى القائمة الرئيسية؟
Save and go|לשמור ולעבור|احفظ واذهب
Go without saving|לעבור בלי לשמור|اذهب دون حفظ
Exit HAWK Skybound?|לצאת מ-HAWK Skybound?|الخروج من HAWK Skybound؟
Save and exit|לשמור ולצאת|احفظ واخرج
Exit without saving|לצאת בלי לשמור|اخرج دون حفظ
Keep playing|להמשיך לשחק|تابع اللعب
Save this game to continue it later, or stop without saving. A game goes to the history only when it ends.|אפשר לשמור את המשחק ולהמשיך אחר כך, או לעצור בלי לשמור. משחק נכנס להיסטוריה רק כשהוא מסתיים.|احفظ اللعبة لمتابعتها لاحقًا، أو توقف دون حفظ. تدخل اللعبة السجل فقط عند انتهائها.
Resume|המשך|متابعة
Main Menu|תפריט ראשי|القائمة الرئيسية
Step Away|הפסקה|استراحة
Paused|מושהה|متوقفة
A bird plays for you until you come back|ציפור משחקת במקומכם עד שתחזרו|يلعب طائر بدلًا منك حتى تعود
The Owl plays for whoever steps away. A game it helped with brings that player no trophies.|הינשוף משחק במקום מי שיוצא להפסקה. משחק שהוא עזר בו לא מזכה את השחקן בגביעים.|تلعب البومة مكان من يستريح. اللعبة التي ساعدت فيها لا تمنح اللاعب كؤوسًا.
I'm back|חזרתי|عدتُ
Welcome back, {}|ברוך שובך, {1}|أهلًا بعودتك يا {1}
Play on|ממשיכים|تابع
Nothing yet: {}'s turn didn't come.|עדיין כלום: התור של {1} לא הגיע.|لا شيء بعد: لم يحن دور {1}.
Still #% of the way home.|עדיין {1}% מהדרך הביתה.|لا يزال {1}% من الطريق إلى البيت.
GAME|משחק|اللعبة
DATE|תאריך|التاريخ
TIME|זמן|الوقت
PLAYERS (BY PLACE)|שחקנים (לפי מקום)|اللاعبون (حسب المركز)
No games yet.|אין עדיין משחקים.|لا ألعاب بعد.
Hall of the Hawks|היכל הנצים|قاعة البزاة
NAME|שם|الاسم
WINS|ניצחונות|الانتصارات
GAMES|משחקים|الألعاب
CAPTURES|אכילות|الأسر
ANSWERS|תשובות|الإجابات
Hunt Report|דוח הציד|تقرير الصيد
Save picture|שמירת תמונה|احفظ الصورة
Show the numbers|הצגת המספרים|أظهر الأرقام
What if?|מה אם?|ماذا لو؟
Watch the race in the sky|צפייה במרוץ בשמיים|شاهد السباق في السماء
Sharpest Talon|הטופר החד|أحدّ مخلب
Most captures|הכי הרבה אכילות|أكثر أسرًا
Scholar of the Nest|מלומד הקן|عالِم العش
Best answers|התשובות הטובות ביותר|أفضل الإجابات
Comeback Flight|מהפך|رحلة العودة
Best comeback|המהפך הטוב ביותר|أفضل عودة
Lucky Feather|נוצת המזל|ريشة الحظ
Luckiest dice|הקוביות הכי ברות מזל|أوفر النرد حظًا
Replay|הילוך חוזר|إعادة
Pause|השהיה|إيقاف
Step back|צעד אחורה|خطوة للخلف
Step forward|צעד קדימה|خطوة للأمام
Close the replay|סגירת ההילוך החוזר|أغلق الإعادة
Real game|המשחק האמיתי|اللعبة الحقيقية
Play Again|משחק נוסף|العب مجددًا
Final Round|הסיבוב האחרון|الجولة النهائية
Next Round|הסיבוב הבא|الجولة التالية
ROUND OVER|הסיבוב נגמר|انتهت الجولة
Still in the sky|עדיין בשמיים|ما زالوا في السماء
{} is out|{1} יוצא מהמשחק|خرج {1}
Waiting for {} to start the next round|מחכים ש{1} יתחיל את הסיבוב הבא|بانتظار أن يبدأ {1} الجولة التالية
{} can start another game|{1} יכול להתחיל משחק נוסף|يمكن لـ{1} بدء لعبة أخرى
The host|המארח|المضيف
THE SKY BELONGS TO|השמיים שייכים ל|السماء ملكٌ لـ
1st|ראשון|الأول
2nd|שני|الثاني
3rd|שלישי|الثالث
4th|רביעי|الرابع
#st   {}|מקום {1}   {2}|المركز {1}   {2}
#nd   {}|מקום {1}   {2}|المركز {1}   {2}
#rd   {}|מקום {1}   {2}|المركز {1}   {2}
#th   {}|מקום {1}   {2}|المركز {1}   {2}
Practise {}|תרגול: {1}|تدرّب: {1}
Practise again|תרגול נוסף|تدرّب مجددًا
No missed questions. When you get one wrong in a game, it waits here for you.|אין שאלות שפספסתם. כשתטעו בשאלה במשחק, היא תחכה לכם כאן.|لا أسئلة فائتة. عندما تخطئ في سؤال أثناء اللعب سينتظرك هنا.
There are no questions to practise.|אין שאלות לתרגול.|لا أسئلة للتدريب.
# question is waiting. Answer one right # times in a row and it is done.|שאלה {1} מחכה. ענו עליה נכון {2} פעמים ברצף והיא נעלמת.|سؤال {1} ينتظر. أجب عنه صحيحًا {2} مرات متتالية وينتهي.
# questions are waiting. Answer one right # times in a row and it is done.|{1} שאלות מחכות. ענו על שאלה נכון {2} פעמים ברצף והיא נעלמת.|{1} أسئلة تنتظر. أجب عن سؤال صحيحًا {2} مرات متتالية وينتهي.
Any # questions|{1} שאלות כלשהן|أي {1} أسئلة
# questions|{1} שאלות|{1} أسئلة
QUESTION # OF #|שאלה {1} מתוך {2}|السؤال {1} من {2}
Esc to leave|Esc ליציאה|Esc للخروج
it stays in Practice|היא נשארת בתרגול|يبقى في التدريب
it goes to Practice|היא עוברת לתרגול|ينتقل إلى التدريب
you know it now|עכשיו אתם יודעים|أصبحت تعرفه
once more to let it go|עוד פעם אחת והיא נעלמת|مرة أخرى وينتهي
Next|הבא|التالي
Finish|סיום|إنهاء
# of # right|{1} מתוך {2} נכונות|{1} من {2} صحيحة
# of # answers right|{1} מתוך {2} תשובות נכונות|{1} من {2} إجابات صحيحة
# of # answers right. Weakest: {}|{1} מתוך {2} תשובות נכונות. הנושא החלש: {3}|{1} من {2} إجابات صحيحة. الأضعف: {3}
# of #|{1} מתוך {2}|{1} من {2}
No question is waiting any more.|אין עוד שאלות שמחכות.|لا أسئلة تنتظر بعد الآن.
# still waiting for practice.|עוד {1} מחכות לתרגול.|{1} لا تزال تنتظر التدريب.
No questions answered yet.|עדיין לא נענו שאלות.|لم يُجب عن أسئلة بعد.
not asked yet|עוד לא נשאל|لم يُسأل بعد
Nothing here yet. Play a game: every question you answer counts for its course topic, and a finished game can bring a trophy.|עדיין אין כאן כלום. שחקו משחק: כל שאלה שתענו נספרת לנושא שלה בקורס, ומשחק שהסתיים יכול להביא גביע.|لا شيء هنا بعد. العب لعبة: كل سؤال تجيب عنه يُحسب لموضوعه في المساق، واللعبة المكتملة قد تجلب كأسًا.
Trophies|גביעים|الكؤوس
New trophy|גביע חדש|كأس جديدة
New trophies|גביעים חדשים|كؤوس جديدة
The highest league|הליגה הגבוהה ביותר|أعلى دوري
# to {}|עוד {1} עד {2}|{1} حتى {2}
Reviews and inspections|סקרים וביקורות|المراجعات والتفتيش
Testing|בדיקות|الاختبار
Architecture and models|ארכיטקטורה ומודלים|المعمارية والنماذج
Requirements and risk|דרישות וסיכונים|المتطلبات والمخاطر
Design and usability|עיצוב ושימושיות|التصميم وسهولة الاستخدام
Maintenance and evolution|תחזוקה ואבולוציה|الصيانة والتطور
Development methods|שיטות פיתוח|أساليب التطوير
General|כללי|عام
First Flight|טיסה ראשונה|الرحلة الأولى
Finish a game|לסיים משחק|أنهِ لعبة
Sky Crown|כתר השמיים|تاج السماء
Win a game|לנצח במשחק|اربح لعبة
High Winds|רוחות חזקות|رياح عاتية
Win on Hard|לנצח ברמה קשה|اربح على المستوى الصعب
Hawk Tamer|מאלף הנץ|مروّض الباز
Come in ahead of The Hawk|לסיים לפני הנץ|تفوّق على الباز
Three Talons|שלושה טפרים|ثلاثة مخالب
Capture 3 pieces in one game|לאכול 3 כלים במשחק אחד|ائسر 3 قطع في لعبة واحدة
Untouched|ללא פגע|لم يُمسّ
Win without losing a piece|לנצח בלי לאבד כלי|اربح دون خسارة قطعة
Late Wind|רוח מאוחרת|ريح متأخرة
Win after being 25% of the way behind|לנצח אחרי פיגור של 25% מהדרך|اربح بعد تأخر 25% من الطريق
Clear Mind|ראש צלול|ذهن صافٍ
3 or more questions in a game, all right|3 שאלות או יותר במשחק, כולן נכון|3 أسئلة أو أكثر في لعبة، كلها صحيحة
Scholar|מלומד|عالِم
50 right answers in all|50 תשובות נכונות בסך הכול|50 إجابة صحيحة إجمالًا
Every Current|כל הזרמים|كل التيارات
A right answer in every course topic|תשובה נכונה בכל נושא בקורס|إجابة صحيحة في كل موضوع من المساق
Bronze {}|ארד {1}|برونزي {1}
Silver {}|כסף {1}|فضي {1}
Gold {}|זהב {1}|ذهبي {1}
Diamond {}|יהלום {1}|ماسي {1}
Champion {}|אלוף {1}|بطل {1}
Legend {}|אגדה {1}|أسطورة {1}
Unreal|על־אנושי|خارق
""";

    private static final String STORE = """
Store|חנות|المتجر
Open the store|פתיחת החנות|افتح المتجر
new looks for the coins you earn|מראה חדש במטבעות שמרוויחים|مظهر جديد بالعملات التي تكسبها
Coins|מטבעות|العملات
{} coins|{1} מטבעות|{1} عملة
+# coins|\u200F\u200E+{1} מטבעות|\u200F\u200E+{1} عملة
Playing online|משחק ברשת|اللعب عبر الشبكة
The coins couldn't be saved. Is the disk full, or the folder read-only?|לא ניתן לשמור את המטבעות. אולי הדיסק מלא, או שהתיקייה פתוחה לקריאה בלבד?|تعذّر حفظ العملات. هل القرص ممتلئ، أم المجلد للقراءة فقط؟
Skyborn|סט השמיים|طقم السماء
Skyborn Pawns|כלי השמיים|قطع السماء
Skyborn Dice|קוביות השמיים|نرد السماء
Skyborn Trail|שובל השמיים|أثر السماء
Crystal and clouds|קריסטל ועננים|كريستال وغيوم
Royal Hawk|סט הנץ המלכותי|طقم الباز الملكي
Royal Hawk Pawns|כלי הנץ המלכותי|قطع الباز الملكي
Royal Hawk Dice|קוביות הנץ המלכותי|نرد الباز الملكي
Royal Hawk Trail|שובל הנץ המלכותי|أثر الباز الملكي
Deep colours and gold feathers|צבעים עמוקים ונוצות זהב|ألوان عميقة وريش ذهبي
Frozen Kingdom|סט הממלכה הקפואה|طقم المملكة المتجمدة
Frozen Kingdom Pawns|כלי הממלכה הקפואה|قطع المملكة المتجمدة
Frozen Kingdom Dice|קוביות הממלכה הקפואה|نرد المملكة المتجمدة
Frozen Kingdom Trail|שובל הממלכה הקפואה|أثر المملكة المتجمدة
Celestial|סט הכוכבים|طقم النجوم
Celestial Pawns|כלי הכוכבים|قطع النجوم
Celestial Dice|קוביות הכוכבים|نرد النجوم
Celestial Trail|שובל הכוכבים|أثر النجوم
Ember Phoenix|סט עוף החול|طقم طائر الفينيق
Ember Phoenix Pawns|כלי עוף החול|قطع طائر الفينيق
Ember Phoenix Dice|קוביות עוף החול|نرد طائر الفينيق
Ember Phoenix Trail|שובל עוף החול|أثر طائر الفينيق
Emerald Forest|סט יער האזמרגד|طقم غابة الزمرد
Emerald Forest Pawns|כלי יער האזמרגד|قطع غابة الزمرد
Emerald Forest Dice|קוביות יער האזמרגד|نرد غابة الزمرد
Emerald Forest Trail|שובל יער האזמרגד|أثر غابة الزمرد
Ice and snowflakes|קרח ופתיתי שלג|جليد ورقاقات ثلج
Night sky and stardust|שמי לילה ואבק כוכבים|سماء ليلية وغبار نجوم
Dark stone and glowing fire|אבן כהה ואש לוהטת|حجر داكن ونار متوهجة
Carved wood and leaves|עץ מגולף ועלים|خشب منحوت وأوراق شجر
# of # owned|{1} מתוך {2} ברשותך|لديك {1} من {2}
Symbols|סמלים|الرموز
Victories|ניצחונות|الفوز
Frames|מסגרות|الإطارات
Titles|תארים|الألقاب
Boards|לוחות|الألواح
On the front of your pawns|בחזית הכלים שלך|على واجهة قطعك
When you capture a piece|כשאוכלים כלי|عند أسر قطعة
When you win a game|כשמנצחים במשחק|عند الفوز بلعبة
Around your name|מסביב לשם שלך|حول اسمك
Under your name|מתחת לשם שלך|تحت اسمك
Your own board and sky; other players see theirs|הלוח והשמיים שלך; שחקנים אחרים רואים את שלהם|لوحك وسماؤك أنت؛ واللاعبون الآخرون يرون ما يخصهم
Feather|נוצה|ريشة
Star|כוכב|نجمة
Moon|ירח|قمر
Shield|מגן|درع
Snowflake|פתית שלג|رقاقة ثلج
Flame|להבה|شعلة
Lightning|ברק|برق
Wings|כנפיים|جناحان
Hawk Eye|עין הנץ|عين الباز
Crown|כתר|تاج
Feather Burst|פרץ נוצות|انفجار ريش
Ice Shatter|ניפוץ קרח|تحطّم جليد
Star Burst|פרץ כוכבים|انفجار نجوم
Ember Blast|פיצוץ גחלים|انفجار جمر
Lightning Strike|מכת ברק|ضربة برق
Fireworks|זיקוקים|ألعاب نارية
Golden Feathers|נוצות זהב|ريش ذهبي
Northern Lights|זוהר צפוני|الشفق القطبي
Rising Phoenix|עוף החול ממריא|الفينيق الصاعد
Golden Frame|מסגרת זהב|إطار ذهبي
Frost Frame|מסגרת כפור|إطار صقيع
Star Frame|מסגרת כוכבים|إطار نجوم
Ember Frame|מסגרת גחלים|إطار جمر
Leaf Frame|מסגרת עלים|إطار أوراق شجر
Fledgling|גוזל|فرخ
Cloud Walker|מעל העננים|فوق الغيوم
Sharp Talon|טופר חד|مخلب حاد
Question Master|כל התשובות|كل الأجوبة
Storm Rider|רוח סערה|ريح عاصفة
Sky Captain|קפטן השמיים|قبطان السماء
Keeper of the Nest|משמר הקן|حرس العش
Legend of the Sky|אגדת השמיים|أسطورة السماء
Sunset Isles|איי השקיעה|جزر الغروب
Frozen Peaks|פסגות קפואות|قمم متجمدة
Starlit Isles|איים לאור כוכבים|جزر تحت ضوء النجوم
Sets|סטים|الأطقم
Pawns|כלים|القطع
Dice|קוביות|النرد
Trails|שובלים|الآثار
Selected|נבחר|محدّد
Owned|ברשותך|لديك
Equipped|בשימוש|قيد الاستخدام
Buy|קנייה|شراء
Equip|שימוש|استخدم
Take Off|הסרה|إزالة
Cancel|ביטול|إلغاء
Buy {}?|לקנות: {1}?|شراء {1}؟
It costs # coins. Bought items can't be sold back.|המחיר: {1} מטבעות. אי אפשר למכור בחזרה פריט שנקנה.|السعر: {1} عملة. لا يمكن إعادة بيع ما تم شراؤه.
You need {} more coins|חסרים לך {1} מטבעות|تنقصك {1} عملة
Player|שחקן|لاعب
Your name|השם שלך|اسمك
Choose a player|בחירת שחקן|اختر لاعبًا
Trails are not shown while Reduced motion is on|השובלים לא מוצגים כש״פחות תנועה״ פועל|لا تظهر الآثار عندما تكون «حركة أقل» مفعّلة
Earn coins:  finish a game #|מרוויחים מטבעות:  {1}\u00A0על סיום משחק|لكسب العملات:  {1} لإنهاء لعبة
win #, on Hard #|{1}\u00A0על ניצחון, {2}\u00A0ברמה קשה|{1} للفوز، و{2} على المستوى الصعب
a question right for the first time #|{1}\u00A0על תשובה נכונה ראשונה לשאלה|{1} لأول إجابة صحيحة عن سؤال
a capture #|{1}\u00A0על אכילה|{1}\u00A0لأسر\u00A0قطعة
Finished #|סיום: {1}|إنهاء اللعبة: {1}
Won #|ניצחון: {1}|الفوز: {1}
1 new answer #|תשובה חדשה אחת: {1}|إجابة جديدة واحدة: {1}
# new answers #|{1} תשובות חדשות: {2}|إجابات جديدة ({1}): {2}
1 capture #|אכילה אחת: {1}|أسر قطعة واحدة: {1}
# captures #|{1} אכילות: {2}|قطع مأسورة ({1}): {2}
Half coins: no strong opponent|חצי מהמטבעות: אין יריב חזק|نصف العملات: لا خصم قوي
What do you want to play?|במה משחקים?|ماذا تريد أن تلعب؟
With whom?|עם מי?|مع من؟
Chosen|נבחר|مختار
Solo: everyone for themselves.|יחיד: כל אחד לעצמו.|فردي: كل لاعب لنفسه.
Duo: partners in opposite corners.|זוג: שותפים בפינות נגדיות.|ثنائي: شريكان في زاويتين متقابلتين.
This computer|במחשב הזה|هذا الحاسوب
Together at one screen, or against computer players.|יחד מול מסך אחד, או נגד שחקני מחשב.|معًا أمام شاشة واحدة، أو ضد لاعبين حاسوبيين.
Friends, by room code|חברים, עם קוד חדר|أصدقاء، برمز غرفة
Got a code from a friend?|קיבלת קוד מחבר או חברה?|هل وصلك رمز من صديق؟
Change|שינוי|تغيير
Join a room|הצטרפות לחדר|الانضمام إلى غرفة
Room code|קוד החדר|رمز الغرفة
The host has already chosen what you play.|מה משחקים כבר נבחר על ידי המארח.|اختار المضيف مسبقًا ما ستلعبونه.
Your friends choose Play and type this code. They can be anywhere.|החברים בוחרים ״משחק״ ומקלידים את הקוד הזה. הם יכולים להיות בכל מקום.|يختار أصدقاؤك «العب» ويكتبون هذا الرمز. يمكنهم أن يكونوا في أي مكان.
The others choose Play and type this code. If Windows asks, allow access.|האחרים בוחרים ״משחק״ ומקלידים את הקוד הזה. אם Windows שואל, יש לאשר גישה.|يختار الآخرون «العب» ويكتبون هذا الرمز. إذا سأل Windows فاسمح بالوصول.
Coins and store|מטבעות וחנות|العملات والمتجر
Finishing a game pays 100 coins, winning 500 (800 on Hard), a question right for the first time 50, a capture 25. Without an opponent stronger than Sparrow or a player at another computer, it is half, except in Ranked. A knockout pays once, at the end. The store has sets, symbols for your pawns, capture and victory effects, name frames, titles and boards. They change only how things look. Coins belong to an account: a guest earns none.|סיום משחק מזכה ב-100 מטבעות, ניצחון ב-500 (ברמה קשה 800), תשובה נכונה ראשונה על שאלה ב-50 ואכילה ב-25. בלי יריב חזק מדרור או שחקן במחשב אחר מקבלים חצי, חוץ ממשחק מדורג. נוקאאוט משלם פעם אחת, בסוף. בחנות יש סטים, סמלים לכלים, אפקטים לאכילה ולניצחון, מסגרות לשם, תארים ולוחות. הם משנים רק את המראה. המטבעות שייכים לחשבון: אורח לא מרוויח מטבעות.|إنهاء لعبة يمنح 100 عملة، والفوز 500 (800 على المستوى الصعب)، وأول إجابة صحيحة عن سؤال 50، وأسر قطعة 25. دون خصم أقوى من العصفور أو لاعب على حاسوب آخر تحصل على النصف، إلا في المصنّفة. الإقصاء يدفع مرة واحدة في النهاية. في المتجر أطقم ورموز للقطع ومؤثرات للأسر والفوز وإطارات للاسم وألقاب وألواح. كلها تغيّر المظهر فقط. العملات تخص الحساب: لا يكسب الضيف أي عملات.
In Play, choose the mode and then with whom. Open a room and give friends its code; they can be anywhere. Or find a match with players from anywhere, in every mode; in Ranked they are near your rank. Everyone has 60 seconds for a choice. Who drops out is played by the Owl and can come back with the same name and code. The chat (T) is seen and heard; with strangers it has ready phrases only.|ב״משחק״ בוחרים סוג משחק ואז עם מי. פתחו חדר ותנו לחברים את הקוד; הם יכולים להיות בכל מקום. אפשר גם למצוא משחק עם שחקנים מכל מקום, בכל סוג משחק; במדורג הם בדרגה דומה. לכל בחירה 60 שניות. מי שמתנתק מוחלף בינשוף ויכול לחזור עם אותו שם וקוד. את הצ׳אט (T) רואים ושומעים; עם זרים יש בו רק משפטים מוכנים.|في «العب» اختر نوع اللعبة ثم مع من. افتح غرفة وأعطِ أصدقاءك رمزها؛ يمكنهم أن يكونوا في أي مكان. أو ابحث عن لعبة مع لاعبين من أي مكان، في كل أنواع اللعب؛ وفي المصنّفة يكونون قريبين من رتبتك. لكل اختيار 60 ثانية. من ينقطع تلعب البومة مكانه ويمكنه العودة بالاسم والرمز نفسيهما. الدردشة (T) تُرى وتُسمع؛ ومع الغرباء فيها عبارات جاهزة فقط.
""";

    private static final String ACCOUNTS = """
Administrator sign-in|כניסת מנהל|دخول المدير
Only the administrator can add, change or delete questions.|רק המנהל יכול להוסיף, לשנות או למחוק שאלות.|المدير فقط يمكنه إضافة الأسئلة أو تعديلها أو حذفها.
Reload|טעינה מחדש|إعادة التحميل
All|הכול|الكل
New question|שאלה חדשה|سؤال جديد
Question #|שאלה {1}|السؤال {1}
Question|השאלה|السؤال
Answers: press the number of the correct one|תשובות: לוחצים על המספר של התשובה הנכונה|الإجابات: اضغط رقم الإجابة الصحيحة
This is the correct answer|זו התשובה הנכונה|هذه هي الإجابة الصحيحة
Add Question|הוספת שאלה|إضافة السؤال
Save Changes|שמירת השינויים|حفظ التغييرات
Delete|מחיקה|حذف
Keep|להשאיר|إبقاء
Delete this question? This can't be undone.|למחוק את השאלה? אי אפשר לבטל את זה.|هل تريد حذف هذا السؤال؟ لا يمكن التراجع عن ذلك.
No questions to show.|אין שאלות להצגה.|لا توجد أسئلة لعرضها.
# questions: # easy, # medium, # hard|{1} שאלות: {2} קלות, {3} בינוניות, {4} קשות|{1} سؤالًا: {2} سهلة، {3} متوسطة، {4} صعبة
Working with the online question database...|עובדים מול מאגר השאלות ברשת...|جارٍ الاتصال بقاعدة الأسئلة على الشبكة...
Loading the questions from the online question database...|טוענים את השאלות ממאגר השאלות ברשת...|جارٍ تحميل الأسئلة من قاعدة الأسئلة على الشبكة...
Question # was added. It is used from the next game.|שאלה {1} נוספה. היא תופיע מהמשחק הבא.|أُضيف السؤال {1}. سيُستخدم ابتداءً من اللعبة التالية.
Question # was saved. It is used from the next game.|שאלה {1} נשמרה. היא תופיע מהמשחק הבא.|حُفظ السؤال {1}. سيُستخدم ابتداءً من اللعبة التالية.
Question # was deleted. The next game won't ask it.|שאלה {1} נמחקה. היא לא תופיע במשחק הבא.|حُذف السؤال {1}. لن يظهر في اللعبة التالية.
Question # wasn't deleted.|שאלה {1} לא נמחקה.|لم يُحذف السؤال {1}.
Nothing to save: the question is unchanged.|אין מה לשמור: השאלה לא השתנתה.|لا شيء للحفظ: لم يتغيّر السؤال.
Wrong username or password.|שם המשתמש או הסיסמה שגויים.|اسم المستخدم أو كلمة المرور غير صحيحة.
Who is playing?|מי משחק?|من يلعب؟
Sign In|התחברות|تسجيل الدخول
Sign Up|הרשמה|إنشاء حساب
Sign Out|התנתקות|تسجيل الخروج
Signed in|חשבון מחובר|تم تسجيل الدخول
Play as Guest|משחק כאורח|العب كضيف
A guest can play everything except Ranked. Only finished Classic games are kept, in the history.|אורח יכול לשחק בהכול חוץ ממדורג. רק משחקים קלאסיים שהסתיימו נשמרים, בהיסטוריה.|يمكن للضيف لعب كل شيء ما عدا المصنّفة. تُحفظ فقط المباريات الكلاسيكية المكتملة، في السجل.
You can play everything except Ranked. Only finished Classic games are kept, in the history.|אפשר לשחק בהכול חוץ ממדורג. רק משחקים קלאסיים שהסתיימו נשמרים, בהיסטוריה.|يمكنك لعب كل شيء ما عدا المصنّفة. تُحفظ فقط المباريات الكلاسيكية المكتملة، في السجل.
Guest|אורח|ضيف
Admin|מנהל|مدير
Account|חשבון|الحساب
Your account|החשבון שלך|حسابك
Password|סיסמה|كلمة المرور
Old password|הסיסמה הישנה|كلمة المرور القديمة
New password|סיסמה חדשה|كلمة مرور جديدة
The same again|שוב אותה סיסמה|كلمة المرور مرة أخرى
At least 6 characters. A forgotten password can't be recovered.|לפחות 6 תווים. אי אפשר לשחזר סיסמה שנשכחה.|6 أحرف على الأقل. لا يمكن استعادة كلمة مرور منسية.
Change Password|שינוי סיסמה|تغيير كلمة المرور
Your password was changed.|הסיסמה שונתה.|تم تغيير كلمة المرور.
Checking…|בודק…|جارٍ التحقق…
Write a name|יש לכתוב שם|اكتب اسمًا
Write a password|יש לכתוב סיסמה|اكتب كلمة مرور
Write the password a second time|יש לכתוב את הסיסמה פעם שנייה|اكتب كلمة المرور مرة ثانية
The two passwords are different|שתי הסיסמאות שונות|كلمتا المرور مختلفتان
The password needs at least 6 characters.|בסיסמה צריכים להיות לפחות 6 תווים.|يجب أن تتكوّن كلمة المرور من 6 أحرف على الأقل.
The password is too long.|הסיסמה ארוכה מדי.|كلمة المرور طويلة جدًا.
The name or the password is wrong.|השם או הסיסמה שגויים.|الاسم أو كلمة المرور غير صحيحة.
Too many wrong passwords. Try again in # seconds.|יותר מדי סיסמאות שגויות. אפשר לנסות שוב בעוד {1} שניות.|كلمات مرور خاطئة كثيرة. حاول مجددًا بعد {1} ثانية.
This name can't be used. Choose another one, or sign in.|אי אפשר להשתמש בשם הזה. אפשר לבחור שם אחר, או להתחבר.|لا يمكن استخدام هذا الاسم. اختر اسمًا آخر، أو سجّل الدخول.
This name has already played here. Its rank, trophies and coins become yours.|השם הזה כבר שיחק כאן. הדרגה, הגביעים והמטבעות שלו יעברו אליך.|سبق أن لعب هذا الاسم هنا. ستصبح رتبته وكؤوسه وعملاته لك.
The account works now, but it couldn't be saved. Is the disk full, or the folder read-only?|החשבון פועל עכשיו, אבל לא ניתן לשמור אותו. אולי הדיסק מלא, או שהתיקייה פתוחה לקריאה בלבד?|الحساب يعمل الآن، لكن تعذّر حفظه. هل القرص ممتلئ، أم المجلد للقراءة فقط؟
Can't sign in now: {}.|לא ניתן להתחבר עכשיו: {1}.|يتعذّر تسجيل الدخول الآن: {1}.
Something went wrong. Try again.|משהו השתבש. אפשר לנסות שוב.|حدث خطأ ما. حاول مجددًا.
Manage Questions|ניהול שאלות|إدارة الأسئلة
Every item is yours, and your games are not recorded.|כל הפריטים שלך, והמשחקים שלך לא נרשמים.|كل العناصر لك، ولا تُسجَّل ألعابك.
Unlimited coins|מטבעות ללא הגבלה|عملات بلا حدود
Rank to show|דרגה לתצוגה|الرتبة المعروضة
Only for show. It changes no real rank.|לתצוגה בלבד. שום דרגה אמיתית לא משתנה.|للعرض فقط. لا تتغيّر أي رتبة حقيقية.
None|ללא|بدون
Bronze|ארד|برونزي
Silver|כסף|فضي
Gold|זהב|ذهبي
Diamond|יהלום|ماسي
Champion|אלוף|بطل
Legend|אגדה|أسطورة
Who sits here?|מי יושב כאן?|من يجلس هنا؟
New here? Sign Up|פעם ראשונה כאן? הרשמה|أول مرة هنا؟ أنشئ حسابًا
I have an account|כבר יש לי חשבון|لديّ حساب
Sign up to earn coins|הרשמה כדי להרוויח מטבעות|أنشئ حسابًا لكسب العملات
Coins and what you buy are kept in your account|המטבעות ומה שקונים נשמרים בחשבון|تُحفظ العملات وما تشتريه في حسابك
Shown with the rest of the set|מוצג עם שאר הסט|معروض مع بقية الطقم
Sign in to play Ranked|כדי לשחק מדורג צריך להתחבר|سجّل الدخول للعب المصنّفة
A rank belongs to an account. A guest can play everything else.|דרגה שייכת לחשבון. אורח יכול לשחק בכל השאר.|الرتبة تخص الحساب. يمكن للضيف لعب كل ما عداها.
Ranked needs everyone signed in|במשחק מדורג כולם צריכים להיות מחוברים|تتطلب المصنّفة أن يسجّل الجميع الدخول
Ranked is played with the name of your account.|במדורג משחקים בשם של החשבון.|تُلعب المصنّفة باسم حسابك.
Choose another name for playing online.|יש לבחור שם אחר למשחק ברשת.|اختر اسمًا آخر للعب عبر الشبكة.
This Ranked game waits for its players. Sign in to continue it.|משחק המדורג הזה מחכה לשחקנים שלו. יש להתחבר כדי להמשיך בו.|هذه اللعبة المصنّفة تنتظر لاعبيها. سجّل الدخول لمتابعتها.
The host chose Ranked, and that needs an account. Sign in to play it.|במשחק הזה נבחר מדורג, ובשבילו צריך חשבון. יש להתחבר כדי לשחק.|اختار المضيف المصنّفة، وهي تتطلب حسابًا. سجّل الدخول لتلعبها.
The match ends for everyone, and nobody gets coins for it.|המשחק ייגמר לכולם, ואף אחד לא יקבל עליו מטבעות.|تنتهي اللعبة للجميع، ولن يحصل أحد على عملات منها.
Accounts|חשבונות|الحسابات
Sign up with a name and a password, and your rank, trophies and coins are kept, on this computer only. A forgotten password can't be recovered. A guest can play everything except Ranked. Only finished Classic games are kept, in the history. The administrator manages the questions, and those games are not recorded.|נרשמים עם שם וסיסמה, והדרגה, הגביעים והמטבעות נשמרים, במחשב הזה בלבד. אי אפשר לשחזר סיסמה שנשכחה. אורח יכול לשחק בהכול חוץ ממדורג. רק משחקים קלאסיים שהסתיימו נשמרים, בהיסטוריה. המנהל אחראי על השאלות, והמשחקים שלו לא נרשמים.|أنشئ حسابًا باسم وكلمة مرور، فتُحفظ رتبتك وكؤوسك وعملاتك، على هذا الحاسوب فقط. لا يمكن استعادة كلمة مرور منسية. يمكن للضيف لعب كل شيء ما عدا المصنّفة. تُحفظ فقط المباريات الكلاسيكية المكتملة، في السجل. المدير يدير الأسئلة، ولا تُسجَّل ألعابه.
""";

    private static final String GAME = """
Roll|הטלה|ارمِ النرد
Hawk Vision|ראיית הנץ|رؤية الباز
Hawk's Advice|עצת הנץ|نصيحة الباز
Lucky Hint|רמז מזל|تلميح الحظ
Flat board|לוח שטוח|لوح مسطّح
3D board|לוח תלת־ממדי|لوح ثلاثي الأبعاد
Window|חלון|نافذة
Minimize|מזעור|تصغير
Smaller window (F11)|חלון קטן יותר (F11)|نافذة أصغر (F11)
Close the game|סגירת המשחק|إغلاق اللعبة
Speed {}|מהירות {1}|السرعة {1}
Stop this game and go to the main menu; you can save it first|עצירת המשחק ומעבר לתפריט הראשי; אפשר לשמור קודם|أوقف اللعبة واذهب إلى القائمة الرئيسية؛ يمكنك الحفظ أولًا
Close HAWK Skybound; you can save the game first|סגירת HAWK Skybound; אפשר לשמור קודם|أغلق HAWK Skybound؛ يمكنك الحفظ أولًا
How fast the game moves  (F)|מהירות המשחק  (F)|سرعة اللعبة  (F)
3D or flat board  (B).  In 3D: drag to turn, wheel to come nearer, C for the first view|לוח תלת־ממדי או שטוח  (B).  בתלת־ממד: גרירה לסיבוב, גלגלת להתקרבות, C למבט הראשון|لوح ثلاثي الأبعاد أو مسطّح  (B).  في الثلاثي: اسحب للتدوير، العجلة للاقتراب، C للعرض الأول
Full screen or a window  (F11)|מסך מלא או חלון  (F11)|ملء الشاشة أو نافذة  (F11)
Show the exact numbers|הצגת המספרים המדויקים|أظهر الأرقام الدقيقة
Takes one wrong answer away (H)|מסיר תשובה שגויה אחת (H)|يزيل إجابة خاطئة واحدة (H)
# use left this game|נותר שימוש {1} במשחק|بقي استخدام {1} في هذه اللعبة
# uses left this game|נותרו {1} שימושים במשחק|بقي {1} استخدامات في هذه اللعبة
{} place|מקום {1}|المركز {1}
misses the next turn|מפסיד את התור הבא|يفقد الدور التالي
# castle|{1} בטירה|{1} في القلعة
# track|{1} במסלול|{1} على المسار
# lane|{1} בנתיב הביתה|{1} في الممر
# home|{1} בבית|{1} في البيت
{} plays|{1} משחק במקום|{1} يلعب بدلًا منه
Rolling…|מטיל…|يرمي…
{} is thinking|{1} חושב|{1} يفكّر
Thinking…|חושב…|يفكّر…
Choosing a move…|בוחר מהלך…|يختار نقلة…
Choose the piece|בחרו את הכלי|اختر القطعة
Choose a piece|בחרו כלי|اختر قطعة
Click again to move|לחצו שוב כדי להזיז|انقر مجددًا للتحريك
Choose a piece to send back|בחרו כלי להחזיר אחורה|اختر قطعة لإرجاعها
Answer the question|ענו על השאלה|أجب عن السؤال
Choose an answer|בחרו תשובה|اختر إجابة
keys 1–4|מקשים 1–4|المفاتيح 1–4
Time is up, the Owl plays this one|הזמן נגמר, הינשוף משחק את המהלך|انتهى الوقت، البومة تلعب هذه المرة
# seconds left|נותרו {1} שניות|بقي {1} ثوانٍ
The hawk dives…|הנץ צולל…|ينقضّ الباز…
The hawk is looking…|הנץ מתבונן…|ينظر الباز…
The hawk would move this piece|הנץ היה מזיז את הכלי הזה|كان الباز سيحرّك هذه القطعة
Reading the sky…|קורא את השמיים…|يقرأ السماء…
{} captured {}|{1} אכל את {2}|{1} أسر قطعة {2}
{} strikes back at {}|{1} מחזיר ל{2}|{1} يردّ على {2}
{} takes {}'s piece|{1} אוכל כלי של {2}|{1} يأخذ قطعة {2}
Revenge|נקמה|انتقام
So close to home|כל כך קרוב לבית|قريب جدًا من البيت
move here|לכאן|إلى هنا
takes|אוכל|يأسر
home|בית|بيت
safe|בטוח|آمن
QUESTION SQUARE|משבצת שאלה|مربع سؤال
{} QUESTION|שאלה: רמה {1}|سؤال: المستوى {1}
No question|אין שאלה|لا سؤال
The question bank has no {} question, so this square asks nothing.|אין במאגר שאלה ברמה {1}, ולכן המשבצת לא שואלת דבר.|لا يوجد سؤال بمستوى {1}، لذا لا يسأل هذا المربع شيئًا.
Correct|נכון|صحيح
Not quite|לא מדויק|ليس تمامًا
the piece stays|הכלי נשאר|تبقى القطعة
forward 1 square|משבצת אחת קדימה|مربع واحد للأمام
back 1 square|משבצת אחת אחורה|مربع واحد للخلف
forward # squares|{1} משבצות קדימה|{1} مربعات للأمام
back # squares|{1} משבצות אחורה|{1} مربعات للخلف
HAWK'S INSIGHT|תובנת הנץ|رؤية الباز
SURPRISE|הפתעה|مفاجأة
Straight to the finish|ישר לסיום|مباشرة إلى النهاية
Move an opponent back|להחזיר יריב אחורה|أرجع خصمًا
Back to the castle|חזרה לטירה|العودة إلى القلعة
Back 3 squares|3 משבצות אחורה|3 مربعات للخلف
Lose a turn|הפסד תור|خسارة دور
{} = # steps|{1} = {2} צעדים|{1} = {2} خطوات
{} = 1 step|{1} = צעד אחד|{1} = خطوة واحدة
{} = # steps, or a piece out|{1} = {2} צעדים, או כלי החוצה|{1} = {2} خطوات، أو إخراج قطعة
A 6 brings a piece out|6 מוציא כלי מהטירה|الـ6 تُخرج قطعة من القلعة
Step #|צעדים: {1}|الخطوات: {1}
Step #, or a piece out|צעדים: {1}, או כלי החוצה|الخطوات: {1}، أو إخراج قطعة
UltraBoost roll|הטלת UltraBoost|رمية UltraBoost
This piece flies straight to the finish.|הכלי הזה עף ישר לסיום.|تطير هذه القطعة مباشرة إلى النهاية.
Pick an opponent's piece. The step die is rolled, and it goes back half the roll, rounded up.|בחרו כלי של יריב. מוטלת קוביית הצעדים, והכלי חוזר חצי מהתוצאה, בעיגול למעלה.|اختر قطعة لخصم. يُرمى نرد الخطوات، وترجع نصف الناتج مقرّبًا للأعلى.
This piece returns to its castle.|הכלי הזה חוזר לטירה שלו.|تعود هذه القطعة إلى قلعتها.
This piece goes back 3 squares.|הכלי הזה חוזר 3 משבצות.|ترجع هذه القطعة 3 مربعات.
A turn is lost.|תור אחד אבוד.|ضاع دور.
Roll again now, with the step die and the UltraBoost die.|מטילים שוב עכשיו, עם קוביית הצעדים וקוביית UltraBoost.|ارمِ الآن مجددًا بنرد الخطوات ونرد UltraBoost.
{} brought a piece home|{1} הביא כלי הביתה|أوصل {1} قطعة إلى البيت
Piece home|כלי בבית|قطعة في البيت
FINISHED|סיים|أنهى
takes {} place|מגיע למקום {1}|يحصل على المركز {1}
has all four pieces home|כל ארבעת הכלים בבית|كل قطعه الأربع في البيت
Blocked by {}, turn passes|{1} חוסם, התור עובר|{1} يسدّ الطريق، ينتقل الدور
No move, turn passes|אין מהלך, התור עובר|لا نقلة، ينتقل الدور
Third 6 in a row, turn passes|6 שלישי ברצף, התור עובר|ثالث 6 على التوالي، ينتقل الدور
{} misses their next turn|{1} מפסיד את התור הבא|يفقد {1} دوره التالي
{} misses this turn|{1} מפסיד את התור|يفقد {1} هذا الدور
The extra roll for the 6 is lost|ההטלה הנוספת על ה-6 אבודה|ضاعت الرمية الإضافية للـ6
The piece can't go back|הכלי לא יכול לחזור אחורה|لا يمكن للقطعة الرجوع
No opponent piece can go back|אף כלי יריב לא יכול לחזור אחורה|لا قطعة خصم يمكنها الرجوع
{}'s piece goes back # squares (step die #)|הכלי של {1} חוזר {2} משבצות (קובייה {3})|ترجع قطعة {1} ‏{2} مربعات (النرد {3})
{}'s piece goes back 1 square (step die #)|הכלי של {1} חוזר משבצת אחת (קובייה {2})|ترجع قطعة {1} مربعًا واحدًا (النرد {2})
{}'s piece returns to its castle|הכלי של {1} חוזר לטירה|تعود قطعة {1} إلى قلعتها
{}'s piece flies to the finish|הכלי של {1} עף לסיום|تطير قطعة {1} إلى النهاية
{} rolls again with the UltraBoost die|{1} מטיל שוב עם קוביית UltraBoost|يرمي {1} مجددًا بنرد UltraBoost
Roll again for the earlier 6|הטלה נוספת על ה-6 הקודם|ارمِ مجددًا للـ6 السابق
Rolled a 6, roll again|יצא 6, מטילים שוב|خرج 6، ارمِ مجددًا
All calm: nothing to capture and nothing in danger.|הכול רגוע: אין מה לאכול ואין סכנה.|كل شيء هادئ: لا أسر ولا خطر.
You can capture {}, but {}.|אפשר לאכול את {1}, אבל {2}.|يمكنك أسر {1}، لكن {2}.
You can capture {}.|אפשר לאכול את {1}.|يمكنك أسر {1}.
{} or {}|{1} או {2}|{1} أو {2}
almost anyone|כמעט כל אחד|أي شخص تقريبًا
one of your pieces is in danger|אחד הכלים שלך בסכנה|إحدى قطعك في خطر
some of your pieces are in danger|כמה מהכלים שלך בסכנה|بعض قطعك في خطر
One of your pieces is in danger.|אחד הכלים שלך בסכנה.|إحدى قطعك في خطر.
Some of your pieces are in danger.|כמה מהכלים שלך בסכנה.|بعض قطعك في خطر.
Gold captures {}.|המשבצת הזהובה אוכלת את {1}.|المربع الذهبي يأسر {1}.
You can bring a piece home.|אפשר להביא כלי הביתה.|يمكنك إيصال قطعة إلى البيت.
Every move is safe.|כל המהלכים בטוחים.|كل النقلات آمنة.
Every move is risky.|כל המהלכים מסוכנים.|كل النقلات خطرة.
Green is safe, red is risky.|ירוק בטוח, אדום מסוכן.|الأخضر آمن والأحمر خطر.
Knows this one.|יודע את זה.|يعرف هذا.
A guess.|ניחוש.|تخمين.
Please admire my entrance.|נא להתפעל מהכניסה שלי.|تأمّلوا دخولي من فضلكم.
Elegance always finds a way.|האלגנטיות תמיד מוצאת דרך.|الأناقة تجد طريقها دائمًا.
My feathers stay perfect.|הנוצות שלי נשארות מושלמות.|ريشي يبقى مثاليًا.
This square suits me well.|המשבצת הזו הולמת אותי.|هذا المربع يليق بي.
I do this with style.|אני עושה את זה בסטייל.|أفعل هذا بأناقة.
Beauty is never in a hurry.|היופי אף פעם לא ממהר.|الجمال لا يستعجل أبدًا.
Knock knock, it is only me.|טוק טוק, זה רק אני.|طق طق، هذا أنا فقط.
I believe this seat is mine.|נדמה לי שהמקום הזה שלי.|أظن أن هذا المكان لي.
Surprise is my best trick.|ההפתעה היא הטריק הכי טוב שלי.|المفاجأة أفضل حيلي.
You blinked and I landed.|מצמצת, ואני נחתתי.|رمشتَ فهبطتُ.
I took a small shortcut.|לקחתי קיצור דרך קטן.|سلكتُ طريقًا مختصرًا.
My crest told me to do it.|הציצית שלי אמרה לי לעשות את זה.|عُرفي طلب مني ذلك.
One dive is enough.|צלילה אחת מספיקה.|غطسة واحدة تكفي.
I wait, and then I dive.|אני מחכה, ואז צולל.|أنتظر ثم أنقضّ.
I measured that twice.|מדדתי את זה פעמיים.|قستُ ذلك مرتين.
Patience makes a clean dive.|סבלנות מביאה צלילה נקייה.|الصبر يصنع غطسة متقنة.
I never miss the moment.|אני אף פעם לא מפספס את הרגע.|لا أفوّت اللحظة أبدًا.
That went exactly as planned.|הכול הלך בדיוק לפי התוכנית.|سار كل شيء كما خططت.
Red never backs down.|האדום אף פעם לא נסוג.|الأحمر لا يتراجع أبدًا.
I answer every challenge.|אני נענה לכל אתגר.|ألبّي كل تحدٍّ.
I fly straight through fire.|אני עף ישר דרך האש.|أطير مباشرة عبر النار.
My heart beats like a drum.|הלב שלי הולם כמו תוף.|قلبي يدق كالطبل.
Make way for the red wing.|פנו דרך לכנף האדומה.|أفسحوا الطريق للجناح الأحمر.
The sky burns red today.|השמיים בוערים באדום היום.|السماء تشتعل حمرة اليوم.
Who starts?|מי מתחיל?|من يبدأ؟
{} starts|{1} מתחיל|{1} يبدأ
The hawk leans forward when a piece can be captured. Look where he looks.|הנץ רוכן קדימה כשאפשר לאכול כלי. הביטו לאן שהוא מביט.|ينحني الباز إلى الأمام عندما يمكن أسر قطعة. انظر إلى حيث ينظر.
He sits in the middle and watches. He leans forward when a piece can be captured, dives when it is, and celebrates with the winner. A crown marks who is ahead.|הוא יושב במרכז וצופה. הוא רוכן קדימה כשאפשר לאכול כלי, צולל כשאוכלים אותו וחוגג עם המנצח. כתר מסמן מי מוביל.|يجلس في الوسط ويراقب. ينحني إلى الأمام عندما يمكن أسر قطعة، وينقضّ عند أسرها، ويحتفل مع الفائز. التاج يبيّن المتقدّم.
Move with one press|הזזה בלחיצה אחת|التحريك بنقرة واحدة
Press Space to move|לחצו על רווח כדי להזיז|اضغط المسافة للتحريك
Click a lit piece to move it. Point at it first to see where it lands.|לחצו על כלי מואר כדי להזיז אותו. הצביעו עליו קודם כדי לראות לאן יגיע.|انقر قطعة مضيئة لتحريكها. أشِر إليها أولًا لترى أين تصل.
Moving|תזוזה|التحريك
Point at a lit piece to see its way, and click it to move. For two clicks, one to see and one to move, turn off Move with one press in Settings.|הצביעו על כלי מואר כדי לראות את דרכו, ולחצו עליו כדי להזיז. לשתי לחיצות, אחת לראות ואחת להזיז, כבו את ״הזזה בלחיצה אחת״ בהגדרות.|أشِر إلى قطعة مضيئة لترى طريقها، وانقرها لتحريكها. لنقرتين، واحدة للرؤية وأخرى للتحريك، أوقف «التحريك بنقرة واحدة» في الإعدادات.
Short scenes|סצנות קצרות|مشاهد قصيرة
Peacock|טווס|طاووس
Hoopoe|דוכיפת|هدهد
Kingfisher|שלדג|الرفراف
Cardinal|קרדינל|الكاردينال
Slows the leader.|מאט את המוביל.|يُبطئ المتصدّر.
Advances #.|מתקדם {1}.|يتقدّم {1}.
TIP|טיפ|نصيحة
Press Space or the Roll button. A 6 brings a piece out of the castle.|לחצו על רווח או על ״הטלה״. 6 מוציא כלי מהטירה.|اضغط المسافة أو زر الرمي. الرقم 6 يُخرج قطعة من القلعة.
Click a lit piece to see where it lands, and click it again to move.|לחצו על כלי מואר כדי לראות לאן יגיע, ושוב כדי להזיז.|انقر قطعة مضيئة لترى أين تصل، وانقرها مجددًا لتحريكها.
You can capture: landing on a lone opponent sends it back to its castle.|אפשר לאכול: נחיתה על כלי יריב בודד מחזירה אותו לטירה.|يمكنك الأسر: النزول على قطعة خصم وحيدة يعيدها إلى قلعتها.
A right answer moves your piece forward, a wrong one moves it back.|תשובה נכונה מקדמת את הכלי, תשובה שגויה מחזירה אותו.|الإجابة الصحيحة تقدّم قطعتك، والخاطئة ترجعها.
Click the opponent's piece that should go back.|לחצו על כלי היריב שיחזור אחורה.|انقر قطعة الخصم التي يجب أن ترجع.
Hawk Vision (V) shows chances and dangers on the board, three times a game.|ראיית הנץ (V) מראה סיכויים וסכנות על הלוח, שלוש פעמים במשחק.|رؤية الباز (V) تُظهر الفرص والأخطار على اللوح، ثلاث مرات في اللعبة.
A 6 gives you another roll. A third 6 in a row ends the turn.|6 נותן הטלה נוספת. 6 שלישי ברצף מסיים את התור.|الرقم 6 يمنحك رمية أخرى. ثالث 6 على التوالي ينهي الدور.
Windows has no {} voice, so this isn't read aloud. Add one in Windows: Settings, Time & language, Speech.|אין ב-Windows קול ב{1}, ולכן הטקסט לא מוקרא. אפשר להוסיף: הגדרות, זמן ושפה, דיבור.|لا يوجد في Windows صوت بـ{1}، لذا لا يُقرأ هذا. أضف واحدًا: الإعدادات، الوقت واللغة، الكلام.
Hebrew|עברית|العبرية
Arabic|ערבית|العربية
""";

    private static final String HELP = """
Goal|מטרה|الهدف
Bring your four pieces around the board and home.|להעביר את ארבעת הכלים סביב הלוח והביתה.|أوصل قطعك الأربع حول اللوح إلى البيت.
Modes|סוגי משחק|أنواع اللعبة
Classic: all four pieces home. 2v2: opposite corners together. Knockout: each round the last player is out. Quick: two pieces home. Ranked: Classic or 2v2 for your league.|קלאסי: כל ארבעת הכלים בבית. 2 נגד 2: פינות נגדיות יחד. נוקאאוט: בכל סיבוב האחרון יוצא. מהיר: שני כלים בבית. מדורג: קלאסי או 2 נגד 2 על הליגה שלכם.|كلاسيكي: القطع الأربع في البيت. 2 ضد 2: الزاويتان المتقابلتان معًا. إقصاء: يخرج الأخير كل جولة. سريع: قطعتان في البيت. المصنّفة: كلاسيكي أو 2 ضد 2 من أجل دوريك.
Rolling|הטלה|الرمي
A 6 brings a piece out and rolls again. Three 6s in a row end the turn. On Medium and Hard a second die multiplies the steps: first die × (second die − 1).|6 מוציא כלי ונותן הטלה נוספת. שלוש פעמים 6 ברצף מסיימות את התור. בבינוני ובקשה קובייה שנייה מכפילה: קובייה ראשונה × (שנייה − 1).|الرقم 6 يُخرج قطعة ويمنح رمية أخرى. ثلاث 6 متتالية تنهي الدور. في المتوسط والصعب يضاعف نرد ثانٍ الخطوات: الأول × (الثاني − 1).
Capturing|אכילה|الأسر
Land on a lone opponent to send it back. Two pieces together are a block. Start, star and surprise squares are safe.|נחיתה על יריב בודד מחזירה אותו. שני כלים יחד הם חסימה. משבצות התחלה, כוכב והפתעה בטוחות.|انزل على خصم وحيد لترجعه. قطعتان معًا تشكلان حاجزًا. مربعات البداية والنجمة والمفاجأة آمنة.
Right moves you forward, wrong moves you back: 1, 2 or 3 squares by level. Missed questions wait in Practice.|נכון מקדם, שגוי מחזיר: 1, 2 או 3 משבצות לפי הרמה. שאלות שפספסתם מחכות בתרגול.|الصحيح يقدّمك والخطأ يرجعك: 1 أو 2 أو 3 مربعات حسب المستوى. الأسئلة الفائتة تنتظر في التدريب.
Surprises|הפתעות|المفاجآت
Six kinds, good and bad.|שישה סוגים, טובים ורעים.|ستة أنواع، جيدة وسيئة.
Three times a game: your landing squares, capture chances and risks.|שלוש פעמים במשחק: לאן תגיעו, סיכויי אכילה וסכנות.|ثلاث مرات في اللعبة: مربعات وصولك وفرص الأسر والمخاطر.
The four players|ארבעת השחקנים|اللاعبون الأربعة
Green is the diamond, orange the triangle, blue the circle, red the square: on the islands, on the flat pieces, and as the head of the 3D pieces.|ירוק הוא המעוין, כתום המשולש, כחול העיגול, אדום הריבוע: על האיים, על הכלים השטוחים ובראש הכלים התלת־ממדיים.|الأخضر معيّن، البرتقالي مثلث، الأزرق دائرة، الأحمر مربع: على الجزر وعلى القطع المسطحة وفي رأس القطع ثلاثية الأبعاد.
In the main menu: the questions you got wrong, until you know them. The number is how many wait.|בתפריט הראשי: השאלות שטעיתם בהן, עד שתדעו אותן. המספר הוא כמה מחכות.|في القائمة الرئيسية: الأسئلة التي أخطأت فيها حتى تعرفها. الرقم هو عدد المنتظرة.
Four computer players play and you only watch: Sparrow is a beginner, Falcon attacks, Owl is careful, Hawk is the strongest. They can also take a seat in your own game.|ארבעה שחקני מחשב משחקים ואתם צופים: דרור מתחיל, בז תוקף, ינשוף זהיר, נץ הכי חזק. הם יכולים גם לשבת במשחק שלכם.|أربعة لاعبين حاسوبيين يلعبون وأنت تشاهد: العصفور مبتدئ، الصقر يهاجم، البومة حذرة، الباز الأقوى. ويمكنهم الجلوس في لعبتك أيضًا.
Find a match|מציאת משחק|البحث عن لعبة
Play with friends|משחק עם חברים|اللعب مع الأصدقاء
Players from anywhere. After 30 seconds computer players take the empty seats.|שחקנים מכל מקום. אחרי 30 שניות שחקני מחשב תופסים את המקומות הריקים.|لاعبون من أي مكان. بعد 30 ثانية يأخذ لاعبو الحاسوب المقاعد الفارغة.
Players near your rank, from anywhere. After 30 seconds computer players take the empty seats.|שחקנים בדרגה דומה, מכל מקום. אחרי 30 שניות שחקני מחשב תופסים את המקומות הריקים.|لاعبون قريبون من رتبتك، من أي مكان. بعد 30 ثانية يأخذ لاعبو الحاسوب المقاعد الفارغة.
Open a room and tell your friends its code. They can be anywhere.|פתחו חדר ומסרו לחברים את הקוד. הם יכולים להיות בכל מקום.|افتح غرفة وأعطِ أصدقاءك رمزها. يمكنهم أن يكونوا في أي مكان.
The game server can't be reached, so this room is only for computers on the same Wi-Fi.|אין קשר לשרת המשחק, לכן החדר הזה רק למחשבים באותה רשת Wi-Fi.|لا يمكن الوصول إلى خادم اللعبة، لذا هذه الغرفة فقط للحواسيب على شبكة Wi-Fi نفسها.
The game server can't be reached. Check your internet connection.|אין קשר לשרת המשחק. בדקו את החיבור לאינטרנט.|لا يمكن الوصول إلى خادم اللعبة. تحقق من اتصالك بالإنترنت.
There is no room with this code now. Check it with the host.|אין עכשיו חדר עם הקוד הזה. בדקו אותו עם המארח.|لا توجد غرفة بهذا الرمز الآن. تحقق منه مع المضيف.
Opening the room…|פותחים את החדר…|جارٍ فتح الغرفة…
Looking for players near your rank…|מחפשים שחקנים בדרגה דומה…|نبحث عن لاعبين قريبين من رتبتك…
Looking for opponents…|מחפשים יריבים…|نبحث عن خصوم…
1 player is looking|שחקן אחד מחפש|لاعب واحد يبحث
# players are looking|{1} שחקנים מחפשים|{1} لاعبين يبحثون
The game starts by itself.|המשחק מתחיל לבד.|تبدأ اللعبة من تلقاء نفسها.
Match found|נמצא משחק|عُثر على لعبة
The match fell through|המשחק התבטל|أُلغيت اللعبة
Somebody's connection was lost before the game began.|החיבור של מישהו נותק לפני תחילת המשחק.|انقطع اتصال أحدهم قبل بدء اللعبة.
Look Again|לחפש שוב|ابحث مجددًا
Find Opponents|מציאת יריבים|البحث عن خصوم
Play the Computer|משחק נגד המחשב|اللعب ضد الحاسوب
Stop|עצירה|إيقاف
The connection was lost, the Owl plays for the others|החיבור נותק, הינשוף משחק במקום האחרים|انقطع الاتصال، البومة تلعب مكان الآخرين
The connection to the game server was lost.|החיבור לשרת המשחק נותק.|انقطع الاتصال بخادم اللعبة.
Here you can say these with one click.|כאן אפשר לומר את אלה בלחיצה אחת.|هنا يمكنك قول هذه بنقرة واحدة.
Leagues|ליגות|الدوريات
Only Ranked moves you: winning brings you up from Bronze to Silver, Gold, Diamond, Champion, Legend and Unreal, losing takes you down, right answers help. The highest rank at the table makes the lobby: its computer players, questions and clock. In the other modes a higher league gives you more help.|רק משחק מדורג משנה דרגה: ניצחון מעלה מארד לכסף, זהב, יהלום, אלוף, אגדה ועל־אנושי, הפסד מוריד, ותשובות נכונות עוזרות. הדרגה הגבוהה ביותר בשולחן קובעת את הלובי: שחקני המחשב, השאלות והשעון. בשאר סוגי המשחק ליגה גבוהה נותנת יותר עזרה.|اللعبة المصنّفة وحدها تغيّر رتبتك: الفوز يرفعك من البرونزي إلى الفضي فالذهبي فالماسي فالبطل فالأسطورة فالخارق، والخسارة تُنزلك، والإجابات الصحيحة تساعد. أعلى رتبة على الطاولة تحدد الردهة: لاعبيها الحاسوبيين وأسئلتها وساعتها. في الأنواع الأخرى يمنحك الدوري الأعلى مساعدة أكثر.
Your right answers by course topic, a round on your weakest topic, and ten trophies.|התשובות הנכונות שלכם לפי נושא, סיבוב על הנושא החלש, ועשרה גביעים.|إجاباتك الصحيحة حسب الموضوع، وجولة على أضعف موضوع، وعشر كؤوس.
Esc, then Step Away: the Owl plays for you, and tells you what happened when you are back.|Esc ואז ״הפסקה״: הינשוף משחק במקומכם ומספר מה קרה כשתחזרו.|Esc ثم «استراحة»: تلعب البومة بدلًا منك وتخبرك بما حدث عند عودتك.
Drag to turn it, wheel to come nearer, C for the first view, B for the flat board. F11 is full screen.|גרירה לסיבוב, גלגלת להתקרבות, C למבט הראשון, B ללוח שטוח. F11 מסך מלא.|اسحب للتدوير، العجلة للاقتراب، C للعرض الأول، B للوح المسطّح. F11 ملء الشاشة.
In Settings: Hebrew and Arabic, questions and chat read aloud, a turn clock, quiet music, colour-blind marks and larger text.|בהגדרות: עברית וערבית, הקראת שאלות וצ׳אט, שעון תור, מוזיקה שקטה, סימנים לעיוורי צבעים וטקסט גדול.|في الإعدادات: العبرية والعربية، قراءة الأسئلة والدردشة، مؤقّت الدور، موسيقى هادئة، علامات لعمى الألوان ونص أكبر.
Stopping|עצירה|التوقف
Main menu and Exit game are at the top right and in the pause (Esc). Both ask whether to save.|תפריט ראשי ויציאה נמצאים למעלה מימין ובהשהיה (Esc). שניהם שואלים אם לשמור.|القائمة الرئيسية والخروج أعلى اليمين وفي الإيقاف (Esc). كلاهما يسأل عن الحفظ.
Keys|מקשים|المفاتيح
Space  roll      Tab  next piece      V  vision      H  help      T  chat      1–4  answer      S  skip      F  speed      Esc  pause|רווח: הטלה,  Tab: כלי הבא,  V: ראייה,  H: עזרה,  T: צ׳אט,  1–4: תשובה,  S: דילוג,  F: מהירות,  Esc: השהיה|المسافة: رمي،  Tab: القطعة التالية،  V: رؤية،  H: مساعدة،  T: دردشة،  1–4: إجابة،  S: تخطٍّ،  F: سرعة،  Esc: إيقاف
""";
}
