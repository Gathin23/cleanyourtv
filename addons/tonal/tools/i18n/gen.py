import io, os, sys
res = sys.argv[1]
K = ["app_name","service_desc","effects_on","effects_off","phone","mode_label","toggle_auto","toggle_level","toggle_night",
"state_on","state_off","status_service_off","status_off","status_night","status_app","note","cycle_label",
"preset_flat","preset_cinema","preset_music","preset_bass","preset_voice","preset_night","preset_my1","preset_my2",
"phone_title","phone_how","page_on","page_off","new_code","no_network","turn_on_hint","connected_title","connected_none","connected_since",
"web_connecting","web_automatic","web_by_app","web_night_schedule","web_apps","web_no_change","web_why_night","web_why_app",
"web_revoked_title","web_revoked_body","web_no_connection","web_spectrum"]
L = {}
L[""] = ["Sound","Keeps the Sound equaliser running in the background and switches modes by the app on screen. It reads only the app's name, not the screen, and does not take over any buttons.",
"Effects on","Effects off","Phone","Mode","By app","Volume leveling","Night %1$d–%2$d","on","off",
"Background service is off, the effect stops when you close the app","Factory sound","%1$s by schedule, until %2$d:00","%1$s for %2$s",
"Works in apps. HDMI inputs and Live TV bypass the effect","Sound mode",
"Standard","Cinema","Music","Deep bass","Dialogue","Night","My 1","My 2",
"Control from your phone","Scan the code with your phone camera. The phone has to be on the same network as the TV",
"Page on","Page off","New code","No network connection","Turn the page on to show the code","Connected","No phone connected","since %1$s",
"Connecting to the TV","Automatic","Mode by app","Night by schedule","Apps","No change","%1$s by schedule","%1$s by app",
"This code no longer works","A new code was made on the TV. Scan it again to keep control of the sound","No connection to the TV","Live spectrum and equaliser curve"]
L["pl"] = ["Dźwięk","Utrzymuje korektor aplikacji Dźwięk w tle i przełącza tryby według aplikacji na ekranie. Odczytuje tylko nazwę aplikacji, nie zawartość ekranu, i nie przejmuje żadnych przycisków.",
"Efekty wł.","Efekty wył.","Telefon","Tryb","Według aplikacji","Wyrównanie głośności","Noc %1$d–%2$d","wł.","wył.",
"Usługa w tle jest wyłączona, efekt zniknie po zamknięciu aplikacji","Dźwięk jak fabrycznie","%1$s według godziny, do %2$d:00","%1$s dla %2$s",
"Działa w aplikacjach. Wejścia HDMI i Live TV omijają efekt","Tryb dźwięku",
"Standard","Kino","Muzyka","Mocny bas","Dialogi","Noc","Mój 1","Mój 2",
"Steruj z telefonu","Zeskanuj kod aparatem telefonu. Telefon musi być w tej samej sieci co telewizor",
"Strona włączona","Strona wyłączona","Nowy kod","Brak połączenia z siecią","Włącz stronę, żeby pokazać kod","Połączone","Żaden telefon nie jest połączony","od %1$s",
"Łączenie z telewizorem","Automatycznie","Tryb według aplikacji","Noc według godziny","Aplikacje","Bez zmian","%1$s według godziny","%1$s według aplikacji",
"Ten kod już nie działa","Na telewizorze wygenerowano nowy kod. Zeskanuj go jeszcze raz, żeby dalej sterować dźwiękiem","Brak połączenia z telewizorem","Widmo na żywo i krzywa korektora"]
L["de"] = ["Klang","Hält den Equalizer von Klang im Hintergrund aktiv und wechselt den Modus je nach App auf dem Bildschirm. Liest nur den App-Namen, nicht den Bildschirminhalt, und übernimmt keine Tasten.",
"Effekte an","Effekte aus","Handy","Modus","Nach App","Lautstärkeausgleich","Nacht %1$d–%2$d","an","aus",
"Hintergrunddienst ist aus, der Effekt endet beim Schließen der App","Werksklang","%1$s nach Zeitplan, bis %2$d:00","%1$s für %2$s",
"Wirkt in Apps. HDMI-Eingänge und Live-TV umgehen den Effekt","Klangmodus",
"Standard","Kino","Musik","Kräftiger Bass","Sprache","Nacht","Mein 1","Mein 2",
"Mit dem Handy steuern","Scanne den Code mit der Handykamera. Handy und Fernseher müssen im selben Netzwerk sein",
"Seite an","Seite aus","Neuer Code","Keine Netzwerkverbindung","Schalte die Seite ein, um den Code zu zeigen","Verbunden","Kein Handy verbunden","seit %1$s",
"Verbinde mit dem Fernseher","Automatisch","Modus nach App","Nacht nach Zeitplan","Apps","Keine Änderung","%1$s nach Zeitplan","%1$s nach App",
"Dieser Code gilt nicht mehr","Auf dem Fernseher wurde ein neuer Code erstellt. Scanne ihn erneut, um den Klang weiter zu steuern","Keine Verbindung zum Fernseher","Live-Spektrum und Equalizer-Kurve"]
L["fr"] = ["Son","Garde l'égaliseur de Son actif en arrière-plan et change de mode selon l'appli à l'écran. Ne lit que le nom de l'appli, pas le contenu de l'écran, et ne prend aucune touche.",
"Effets activés","Effets désactivés","Téléphone","Mode","Selon l'appli","Égalisation du volume","Nuit %1$d–%2$d","activé","désactivé",
"Le service en arrière-plan est désactivé, l'effet s'arrête à la fermeture de l'appli","Son d'origine","%1$s selon l'horaire, jusqu'à %2$d:00","%1$s pour %2$s",
"Fonctionne dans les applis. Les entrées HDMI et la TV en direct contournent l'effet","Mode son",
"Standard","Cinéma","Musique","Basses profondes","Dialogues","Nuit","Mon 1","Mon 2",
"Contrôler depuis le téléphone","Scannez le code avec l'appareil photo du téléphone. Le téléphone doit être sur le même réseau que la TV",
"Page activée","Page désactivée","Nouveau code","Pas de connexion réseau","Activez la page pour afficher le code","Connectés","Aucun téléphone connecté","depuis %1$s",
"Connexion à la TV","Automatique","Mode selon l'appli","Nuit selon l'horaire","Applis","Aucun changement","%1$s selon l'horaire","%1$s selon l'appli",
"Ce code ne fonctionne plus","Un nouveau code a été créé sur la TV. Scannez-le à nouveau pour garder le contrôle du son","Pas de connexion à la TV","Spectre en direct et courbe d'égaliseur"]
L["es"] = ["Sonido","Mantiene activo el ecualizador de Sonido en segundo plano y cambia el modo según la app en pantalla. Solo lee el nombre de la app, no el contenido de la pantalla, y no toma ningún botón.",
"Efectos activados","Efectos desactivados","Teléfono","Modo","Según la app","Nivelación de volumen","Noche %1$d–%2$d","sí","no",
"El servicio en segundo plano está desactivado, el efecto se detiene al cerrar la app","Sonido de fábrica","%1$s según horario, hasta las %2$d:00","%1$s para %2$s",
"Funciona en apps. Las entradas HDMI y la TV en directo omiten el efecto","Modo de sonido",
"Estándar","Cine","Música","Graves potentes","Diálogos","Noche","Mío 1","Mío 2",
"Controlar desde el teléfono","Escanea el código con la cámara del teléfono. El teléfono debe estar en la misma red que la TV",
"Página activada","Página desactivada","Código nuevo","Sin conexión de red","Activa la página para mostrar el código","Conectados","Ningún teléfono conectado","desde las %1$s",
"Conectando con la TV","Automático","Modo según la app","Noche según horario","Apps","Sin cambios","%1$s según horario","%1$s según la app",
"Este código ya no funciona","Se creó un código nuevo en la TV. Escanéalo de nuevo para seguir controlando el sonido","Sin conexión con la TV","Espectro en vivo y curva del ecualizador"]
L["it"] = ["Suono","Mantiene attivo l'equalizzatore di Suono in background e cambia modalità in base all'app sullo schermo. Legge solo il nome dell'app, non il contenuto dello schermo, e non prende alcun tasto.",
"Effetti attivi","Effetti disattivi","Telefono","Modalità","In base all'app","Livellamento volume","Notte %1$d–%2$d","sì","no",
"Il servizio in background è disattivato, l'effetto si ferma alla chiusura dell'app","Suono di fabbrica","%1$s secondo l'orario, fino alle %2$d:00","%1$s per %2$s",
"Funziona nelle app. Gli ingressi HDMI e la TV in diretta aggirano l'effetto","Modalità audio",
"Standard","Cinema","Musica","Bassi profondi","Dialoghi","Notte","Mio 1","Mio 2",
"Controlla dal telefono","Inquadra il codice con la fotocamera del telefono. Il telefono deve essere sulla stessa rete della TV",
"Pagina attiva","Pagina disattiva","Nuovo codice","Nessuna connessione di rete","Attiva la pagina per mostrare il codice","Connessi","Nessun telefono connesso","dalle %1$s",
"Connessione alla TV","Automatico","Modalità in base all'app","Notte secondo l'orario","App","Nessuna modifica","%1$s secondo l'orario","%1$s in base all'app",
"Questo codice non funziona più","Sulla TV è stato creato un nuovo codice. Inquadralo di nuovo per continuare a controllare l'audio","Nessuna connessione alla TV","Spettro dal vivo e curva dell'equalizzatore"]
L["pt"] = ["Som","Mantém o equalizador do Som ativo em segundo plano e muda o modo conforme a app no ecrã. Lê apenas o nome da app, não o conteúdo do ecrã, e não assume nenhum botão.",
"Efeitos ligados","Efeitos desligados","Telefone","Modo","Por app","Nivelamento de volume","Noite %1$d–%2$d","ligado","desligado",
"O serviço em segundo plano está desligado, o efeito para ao fechar a app","Som de fábrica","%1$s por horário, até às %2$d:00","%1$s para %2$s",
"Funciona nas apps. As entradas HDMI e a TV em direto ignoram o efeito","Modo de som",
"Padrão","Cinema","Música","Graves fortes","Diálogos","Noite","Meu 1","Meu 2",
"Controlar pelo telefone","Leia o código com a câmara do telefone. O telefone tem de estar na mesma rede que a TV",
"Página ligada","Página desligada","Novo código","Sem ligação à rede","Ligue a página para mostrar o código","Ligados","Nenhum telefone ligado","desde %1$s",
"A ligar à TV","Automático","Modo por app","Noite por horário","Apps","Sem alteração","%1$s por horário","%1$s por app",
"Este código já não funciona","Foi criado um novo código na TV. Leia-o de novo para continuar a controlar o som","Sem ligação à TV","Espetro ao vivo e curva do equalizador"]
L["nl"] = ["Geluid","Houdt de equalizer van Geluid actief op de achtergrond en wisselt de modus per app op het scherm. Leest alleen de naam van de app, niet de inhoud van het scherm, en neemt geen knoppen over.",
"Effecten aan","Effecten uit","Telefoon","Modus","Per app","Volume-egalisatie","Nacht %1$d–%2$d","aan","uit",
"De achtergronddienst staat uit, het effect stopt als je de app sluit","Fabrieksgeluid","%1$s volgens schema, tot %2$d:00","%1$s voor %2$s",
"Werkt in apps. HDMI-ingangen en live tv omzeilen het effect","Geluidsmodus",
"Standaard","Bioscoop","Muziek","Diepe bas","Dialoog","Nacht","Mijn 1","Mijn 2",
"Bedienen met je telefoon","Scan de code met de camera van je telefoon. De telefoon moet op hetzelfde netwerk zitten als de tv",
"Pagina aan","Pagina uit","Nieuwe code","Geen netwerkverbinding","Zet de pagina aan om de code te tonen","Verbonden","Geen telefoon verbonden","sinds %1$s",
"Verbinden met de tv","Automatisch","Modus per app","Nacht volgens schema","Apps","Geen wijziging","%1$s volgens schema","%1$s per app",
"Deze code werkt niet meer","Op de tv is een nieuwe code gemaakt. Scan hem opnieuw om het geluid te blijven bedienen","Geen verbinding met de tv","Live spectrum en equalizercurve"]
L["cs"] = ["Zvuk","Udržuje ekvalizér aplikace Zvuk na pozadí a přepíná režimy podle aplikace na obrazovce. Čte jen název aplikace, ne obsah obrazovky, a nepřebírá žádná tlačítka.",
"Efekty zap.","Efekty vyp.","Telefon","Režim","Podle aplikace","Vyrovnání hlasitosti","Noc %1$d–%2$d","zap.","vyp.",
"Služba na pozadí je vypnutá, efekt skončí po zavření aplikace","Tovární zvuk","%1$s podle času, do %2$d:00","%1$s pro %2$s",
"Funguje v aplikacích. Vstupy HDMI a živé vysílání efekt obcházejí","Režim zvuku",
"Standard","Kino","Hudba","Silné basy","Dialogy","Noc","Můj 1","Můj 2",
"Ovládání z telefonu","Naskenujte kód fotoaparátem telefonu. Telefon musí být ve stejné síti jako televizor",
"Stránka zap.","Stránka vyp.","Nový kód","Žádné připojení k síti","Zapněte stránku, aby se zobrazil kód","Připojeno","Žádný telefon není připojen","od %1$s",
"Připojování k televizoru","Automaticky","Režim podle aplikace","Noc podle času","Aplikace","Beze změny","%1$s podle času","%1$s podle aplikace",
"Tento kód už nefunguje","Na televizoru byl vytvořen nový kód. Naskenujte ho znovu, abyste mohli dál ovládat zvuk","Žádné připojení k televizoru","Živé spektrum a křivka ekvalizéru"]
L["sk"] = ["Zvuk","Udržiava ekvalizér aplikácie Zvuk na pozadí a prepína režimy podľa aplikácie na obrazovke. Číta len názov aplikácie, nie obsah obrazovky, a nepreberá žiadne tlačidlá.",
"Efekty zap.","Efekty vyp.","Telefón","Režim","Podľa aplikácie","Vyrovnanie hlasitosti","Noc %1$d–%2$d","zap.","vyp.",
"Služba na pozadí je vypnutá, efekt skončí po zatvorení aplikácie","Továrenský zvuk","%1$s podľa času, do %2$d:00","%1$s pre %2$s",
"Funguje v aplikáciách. Vstupy HDMI a živé vysielanie efekt obchádzajú","Režim zvuku",
"Štandard","Kino","Hudba","Silné basy","Dialógy","Noc","Môj 1","Môj 2",
"Ovládanie z telefónu","Naskenujte kód fotoaparátom telefónu. Telefón musí byť v rovnakej sieti ako televízor",
"Stránka zap.","Stránka vyp.","Nový kód","Žiadne pripojenie k sieti","Zapnite stránku, aby sa zobrazil kód","Pripojené","Žiadny telefón nie je pripojený","od %1$s",
"Pripájanie k televízoru","Automaticky","Režim podľa aplikácie","Noc podľa času","Aplikácie","Bez zmeny","%1$s podľa času","%1$s podľa aplikácie",
"Tento kód už nefunguje","Na televízore bol vytvorený nový kód. Naskenujte ho znova, aby ste mohli ďalej ovládať zvuk","Žiadne pripojenie k televízoru","Živé spektrum a krivka ekvalizéra"]
L["uk"] = ["Звук","Підтримує еквалайзер Звуку у фоні та перемикає режими за програмою на екрані. Читає лише назву програми, не вміст екрана, і не перехоплює кнопки.",
"Ефекти увімк.","Ефекти вимк.","Телефон","Режим","За програмою","Вирівнювання гучності","Ніч %1$d–%2$d","увімк.","вимк.",
"Фонова служба вимкнена, ефект зникне після закриття програми","Заводський звук","%1$s за розкладом, до %2$d:00","%1$s для %2$s",
"Працює в програмах. Входи HDMI і пряме ТБ обходять ефект","Режим звуку",
"Стандарт","Кіно","Музика","Потужний бас","Діалоги","Ніч","Мій 1","Мій 2",
"Керування з телефона","Скануйте код камерою телефона. Телефон має бути в тій самій мережі, що й телевізор",
"Сторінка увімк.","Сторінка вимк.","Новий код","Немає підключення до мережі","Увімкніть сторінку, щоб показати код","Підключені","Жоден телефон не підключено","з %1$s",
"Підключення до телевізора","Автоматично","Режим за програмою","Ніч за розкладом","Програми","Без змін","%1$s за розкладом","%1$s за програмою",
"Цей код більше не діє","На телевізорі створено новий код. Скануйте його ще раз, щоб і далі керувати звуком","Немає зв’язку з телевізором","Живий спектр і крива еквалайзера"]
L["ru"] = ["Звук","Поддерживает эквалайзер Звука в фоне и переключает режимы по приложению на экране. Читает только название приложения, не содержимое экрана, и не перехватывает кнопки.",
"Эффекты вкл.","Эффекты выкл.","Телефон","Режим","По приложению","Выравнивание громкости","Ночь %1$d–%2$d","вкл.","выкл.",
"Фоновая служба выключена, эффект пропадёт после закрытия приложения","Заводской звук","%1$s по расписанию, до %2$d:00","%1$s для %2$s",
"Работает в приложениях. Входы HDMI и эфирное ТВ обходят эффект","Режим звука",
"Стандарт","Кино","Музыка","Мощный бас","Диалоги","Ночь","Мой 1","Мой 2",
"Управление с телефона","Отсканируйте код камерой телефона. Телефон должен быть в той же сети, что и телевизор",
"Страница вкл.","Страница выкл.","Новый код","Нет подключения к сети","Включите страницу, чтобы показать код","Подключены","Ни один телефон не подключён","с %1$s",
"Подключение к телевизору","Автоматически","Режим по приложению","Ночь по расписанию","Приложения","Без изменений","%1$s по расписанию","%1$s по приложению",
"Этот код больше не действует","На телевизоре создан новый код. Отсканируйте его снова, чтобы продолжить управлять звуком","Нет связи с телевизором","Живой спектр и кривая эквалайзера"]
L["tr"] = ["Ses","Ses ekolayzerini arka planda açık tutar ve ekrandaki uygulamaya göre modu değiştirir. Yalnızca uygulamanın adını okur, ekran içeriğini okumaz ve hiçbir tuşu devralmaz.",
"Efektler açık","Efektler kapalı","Telefon","Mod","Uygulamaya göre","Ses seviyesi dengeleme","Gece %1$d–%2$d","açık","kapalı",
"Arka plan hizmeti kapalı, uygulama kapanınca efekt durur","Fabrika sesi","%1$s zamanlamaya göre, %2$d:00'a kadar","%2$s için %1$s",
"Uygulamalarda çalışır. HDMI girişleri ve canlı TV efekti atlar","Ses modu",
"Standart","Sinema","Müzik","Güçlü bas","Diyalog","Gece","Benim 1","Benim 2",
"Telefondan kontrol","Kodu telefon kamerasıyla tarayın. Telefon TV ile aynı ağda olmalı",
"Sayfa açık","Sayfa kapalı","Yeni kod","Ağ bağlantısı yok","Kodu göstermek için sayfayı açın","Bağlı","Bağlı telefon yok","%1$s'den beri",
"TV'ye bağlanılıyor","Otomatik","Uygulamaya göre mod","Zamanlamaya göre gece","Uygulamalar","Değişiklik yok","%1$s zamanlamaya göre","%1$s uygulamaya göre",
"Bu kod artık geçerli değil","TV'de yeni bir kod oluşturuldu. Sesi kontrol etmeye devam etmek için yeniden tarayın","TV ile bağlantı yok","Canlı spektrum ve ekolayzer eğrisi"]
L["sv"] = ["Ljud","Håller Ljuds equalizer igång i bakgrunden och byter läge efter appen på skärmen. Läser bara appens namn, inte skärmens innehåll, och tar inte över några knappar.",
"Effekter på","Effekter av","Telefon","Läge","Efter app","Volymutjämning","Natt %1$d–%2$d","på","av",
"Bakgrundstjänsten är av, effekten slutar när du stänger appen","Fabriksljud","%1$s enligt schema, till %2$d:00","%1$s för %2$s",
"Fungerar i appar. HDMI-ingångar och live-tv går förbi effekten","Ljudläge",
"Standard","Bio","Musik","Kraftig bas","Dialog","Natt","Min 1","Min 2",
"Styr från telefonen","Skanna koden med telefonens kamera. Telefonen måste vara på samma nätverk som tv:n",
"Sidan på","Sidan av","Ny kod","Ingen nätverksanslutning","Slå på sidan för att visa koden","Anslutna","Ingen telefon ansluten","sedan %1$s",
"Ansluter till tv:n","Automatiskt","Läge efter app","Natt enligt schema","Appar","Ingen ändring","%1$s enligt schema","%1$s efter app",
"Den här koden fungerar inte längre","En ny kod skapades på tv:n. Skanna den igen för att fortsätta styra ljudet","Ingen anslutning till tv:n","Livespektrum och equalizerkurva"]
L["hu"] = ["Hang","A Hang hangszínszabályzóját a háttérben futtatja, és a képernyőn lévő alkalmazás szerint vált módot. Csak az alkalmazás nevét olvassa, a képernyő tartalmát nem, és egy gombot sem vesz át.",
"Effektek be","Effektek ki","Telefon","Mód","Alkalmazás szerint","Hangerő-kiegyenlítés","Éjszaka %1$d–%2$d","be","ki",
"A háttérszolgáltatás ki van kapcsolva, az effekt az alkalmazás bezárásakor leáll","Gyári hang","%1$s időzítve, %2$d:00-ig","%1$s – %2$s",
"Alkalmazásokban működik. A HDMI-bemenetek és az élő TV megkerülik az effektet","Hangmód",
"Normál","Mozi","Zene","Erős basszus","Párbeszéd","Éjszaka","Saját 1","Saját 2",
"Vezérlés telefonról","Olvasd be a kódot a telefon kamerájával. A telefonnak ugyanazon a hálózaton kell lennie, mint a tévének",
"Oldal be","Oldal ki","Új kód","Nincs hálózati kapcsolat","Kapcsold be az oldalt a kód megjelenítéséhez","Csatlakozva","Nincs csatlakoztatott telefon","%1$s óta",
"Csatlakozás a tévéhez","Automatikus","Mód alkalmazás szerint","Éjszaka időzítve","Alkalmazások","Nincs változás","%1$s időzítve","%1$s alkalmazás szerint",
"Ez a kód már nem érvényes","A tévén új kód készült. Olvasd be újra, hogy tovább vezérelhesd a hangot","Nincs kapcsolat a tévével","Élő spektrum és hangszínszabályzó-görbe"]
L["ro"] = ["Sunet","Menține egalizatorul Sunet activ în fundal și schimbă modul după aplicația de pe ecran. Citește doar numele aplicației, nu conținutul ecranului, și nu preia niciun buton.",
"Efecte pornite","Efecte oprite","Telefon","Mod","După aplicație","Egalizare volum","Noapte %1$d–%2$d","pornit","oprit",
"Serviciul de fundal este oprit, efectul se oprește la închiderea aplicației","Sunet din fabrică","%1$s după program, până la %2$d:00","%1$s pentru %2$s",
"Funcționează în aplicații. Intrările HDMI și TV-ul live ocolesc efectul","Mod sunet",
"Standard","Cinema","Muzică","Bas puternic","Dialog","Noapte","Al meu 1","Al meu 2",
"Control de pe telefon","Scanează codul cu camera telefonului. Telefonul trebuie să fie în aceeași rețea cu televizorul",
"Pagină pornită","Pagină oprită","Cod nou","Fără conexiune la rețea","Pornește pagina ca să apară codul","Conectate","Niciun telefon conectat","din %1$s",
"Conectare la televizor","Automat","Mod după aplicație","Noapte după program","Aplicații","Fără schimbare","%1$s după program","%1$s după aplicație",
"Acest cod nu mai funcționează","Pe televizor s-a creat un cod nou. Scanează-l din nou ca să controlezi în continuare sunetul","Fără conexiune la televizor","Spectru live și curba egalizatorului"]

exec(io.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "extra.py"), encoding="utf-8").read())
K = K + K2
for _k in L: L[_k] = L[_k] + L2[_k]

exec(io.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "extra2.py"), encoding="utf-8").read())
K = K + K3
exec(io.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "extra3.py"), encoding="utf-8").read())
K = K + K4
for _k in L: L[_k] = L[_k] + L3[_k] + L4[_k]
for _k in L:
    for _key, _val in OV[_k].items(): L[_k][K.index(_key)] = _val

# Earlier features (per-app modes, the microphone test page, a reverb) left these in the tables above; the app
# no longer uses them, so they are not written.
DROP = {"toggle_auto", "status_app", "web_by_app", "web_apps", "web_no_change", "web_why_app", "web_output",
        "mic_title", "mic_start", "mic_body", "mic_ok", "mic_denied", "mic_insecure", "mic_link",
        "toggle_space", "space_small", "space_medium", "space_large"}
_keep = [i for i, k in enumerate(K) if k not in DROP]
for _k in L: L[_k] = [L[_k][i] for i in _keep]
K = [K[i] for i in _keep]

def esc(v):
    return v.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'").replace('"', '\\"')

for lang, vals in L.items():
    assert len(vals) == len(K), (lang, len(vals))
    d = os.path.join(res, "values" + ("-" + lang if lang else ""))
    os.makedirs(d, exist_ok=True)
    out = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>']
    for k, v in zip(K, vals):
        out.append('    <string name="%s">%s</string>' % (k, esc(v)))
    out.append('</resources>')
    io.open(os.path.join(d, "strings.xml"), "w", encoding="utf-8", newline="\n").write("\n".join(out) + "\n")
print(len(L), "languages")
