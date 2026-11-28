# Fourth batch: the remote button's list, and the service text without app profiles.
K4 = ["cycle_hint", "web_cycle"]
L4 = {
"": ["Hold OK to put it under the remote button", "Under the remote button"],
"pl": ["Przytrzymaj OK, żeby dodać pod przycisk pilota", "Pod przyciskiem pilota"],
"de": ["OK gedrückt halten für die Fernbedienungstaste", "Auf der Fernbedienungstaste"],
"fr": ["Maintenez OK pour l'ajouter au bouton de la télécommande", "Sur le bouton de la télécommande"],
"es": ["Mantén OK para añadirlo al botón del mando", "En el botón del mando"],
"it": ["Tieni premuto OK per metterlo sul tasto del telecomando", "Sul tasto del telecomando"],
"pt": ["Mantenha OK para o pôr no botão do comando", "No botão do comando"],
"nl": ["Houd OK ingedrukt voor de knop op de afstandsbediening", "Op de knop van de afstandsbediening"],
"cs": ["Podržte OK pro přidání na tlačítko ovladače", "Na tlačítku ovladače"],
"sk": ["Podržte OK na pridanie na tlačidlo ovládača", "Na tlačidle ovládača"],
"uk": ["Утримуйте OK, щоб додати на кнопку пульта", "На кнопці пульта"],
"ru": ["Удерживайте OK, чтобы добавить на кнопку пульта", "На кнопке пульта"],
"tr": ["Kumanda tuşuna eklemek için OK'a basılı tutun", "Kumanda tuşunda"],
"sv": ["Håll in OK för att lägga den på fjärrkontrollens knapp", "På fjärrkontrollens knapp"],
"hu": ["Tartsd lenyomva az OK-t a távirányító gombjához", "A távirányító gombján"],
"ro": ["Ține apăsat OK ca să îl pui pe butonul telecomenzii", "Pe butonul telecomenzii"],
}
_SD4 = {
"": "Keeps the Tonal equaliser running in the background and follows the output in use. It reads no screen content and does not take over any buttons.",
"pl": "Utrzymuje korektor Tonal w tle i dopasowuje się do używanego wyjścia. Nie czyta zawartości ekranu i nie przejmuje żadnych przycisków.",
"de": "Hält den Equalizer von Tonal im Hintergrund aktiv und folgt dem genutzten Ausgang. Liest keinen Bildschirminhalt und übernimmt keine Tasten.",
"fr": "Garde l'égaliseur Tonal actif en arrière-plan et suit la sortie utilisée. Ne lit pas le contenu de l'écran et ne prend aucune touche.",
"es": "Mantiene activo el ecualizador de Tonal en segundo plano y sigue la salida en uso. No lee el contenido de la pantalla ni toma ningún botón.",
"it": "Mantiene attivo l'equalizzatore di Tonal in background e segue l'uscita in uso. Non legge il contenuto dello schermo e non prende alcun tasto.",
"pt": "Mantém o equalizador do Tonal ativo em segundo plano e segue a saída em uso. Não lê o conteúdo do ecrã nem assume nenhum botão.",
"nl": "Houdt de equalizer van Tonal actief op de achtergrond en volgt de gebruikte uitgang. Leest geen scherminhoud en neemt geen knoppen over.",
"cs": "Udržuje ekvalizér Tonal na pozadí a řídí se použitým výstupem. Nečte obsah obrazovky a nepřebírá žádná tlačítka.",
"sk": "Udržiava ekvalizér Tonal na pozadí a riadi sa použitým výstupom. Nečíta obsah obrazovky a nepreberá žiadne tlačidlá.",
"uk": "Підтримує еквалайзер Tonal у фоні й підлаштовується під вихід звуку. Не читає вміст екрана й не перехоплює кнопки.",
"ru": "Поддерживает эквалайзер Tonal в фоне и подстраивается под выход звука. Не читает содержимое экрана и не перехватывает кнопки.",
"tr": "Tonal ekolayzerini arka planda açık tutar ve kullanılan çıkışa uyum sağlar. Ekran içeriğini okumaz ve hiçbir tuşu devralmaz.",
"sv": "Håller Tonals equalizer igång i bakgrunden och följer utgången som används. Läser inget skärminnehåll och tar inte över några knappar.",
"hu": "A Tonal hangszínszabályzóját a háttérben futtatja, és a használt kimenethez igazodik. Nem olvassa a képernyő tartalmát, és egy gombot sem vesz át.",
"ro": "Menține egalizatorul Tonal activ în fundal și se adaptează ieșirii folosite. Nu citește conținutul ecranului și nu preia niciun buton.",
}
for _lang in OV: OV[_lang]["service_desc"] = _SD4[_lang]

# Fifth batch: loudness strengths and a shorter hint under "Mode".
K4 += ["loud_light", "loud_medium", "loud_strong"]
_LV = {"": ["light", "medium", "strong"], "pl": ["lekki", "średni", "mocny"], "de": ["leicht", "mittel", "stark"],
       "fr": ["léger", "moyen", "fort"], "es": ["suave", "medio", "fuerte"], "it": ["leggero", "medio", "forte"],
       "pt": ["leve", "médio", "forte"], "nl": ["licht", "middel", "sterk"], "cs": ["slabý", "střední", "silný"],
       "sk": ["slabý", "stredný", "silný"], "uk": ["слабка", "середня", "сильна"], "ru": ["слабая", "средняя", "сильная"],
       "tr": ["hafif", "orta", "güçlü"], "sv": ["lätt", "medel", "stark"], "hu": ["enyhe", "közepes", "erős"],
       "ro": ["ușor", "mediu", "puternic"]}
_HINT = {"": "Hold OK to add to the remote", "pl": "Przytrzymaj OK, by dodać do pilota", "de": "OK halten: auf die Fernbedienung",
         "fr": "Maintenez OK pour la télécommande", "es": "Mantén OK para el mando", "it": "Tieni OK per il telecomando",
         "pt": "Mantenha OK para o comando", "nl": "Houd OK voor de afstandsbediening", "cs": "Podržte OK pro ovladač",
         "sk": "Podržte OK pre ovládač", "uk": "Утримуйте OK для пульта", "ru": "Удерживайте OK для пульта",
         "tr": "Kumanda için OK'a basılı tutun", "sv": "Håll OK för fjärrkontrollen", "hu": "Tartsd az OK-t a távirányítóhoz",
         "ro": "Ține OK pentru telecomandă"}
for _lang in L4:
    L4[_lang][0] = _HINT[_lang]
    L4[_lang] += _LV[_lang]

# Sixth batch: clear voice, bass punch, space and its room sizes.
K4 += ["toggle_voice", "toggle_punch", "toggle_space", "space_small", "space_medium", "space_large"]
_FX = {
"": ["Clear voice", "Bass punch", "Space", "small", "medium", "hall"],
"pl": ["Czysty głos", "Uderzenie basu", "Przestrzeń", "mała", "średnia", "sala"],
"de": ["Klare Stimme", "Bass-Punch", "Raum", "klein", "mittel", "Saal"],
"fr": ["Voix claire", "Punch des basses", "Espace", "petit", "moyen", "salle"],
"es": ["Voz clara", "Pegada de graves", "Espacio", "pequeño", "medio", "sala"],
"it": ["Voce chiara", "Punch dei bassi", "Spazio", "piccolo", "medio", "sala"],
"pt": ["Voz clara", "Impacto dos graves", "Espaço", "pequeno", "médio", "sala"],
"nl": ["Heldere stem", "Baspunch", "Ruimte", "klein", "middel", "zaal"],
"cs": ["Čistý hlas", "Úder basů", "Prostor", "malý", "střední", "sál"],
"sk": ["Čistý hlas", "Úder basov", "Priestor", "malý", "stredný", "sála"],
"uk": ["Чистий голос", "Удар басу", "Простір", "малий", "середній", "зала"],
"ru": ["Чистый голос", "Удар баса", "Пространство", "малое", "среднее", "зал"],
"tr": ["Net ses", "Bas vuruşu", "Alan", "küçük", "orta", "salon"],
"sv": ["Tydlig röst", "Bastryck", "Rymd", "liten", "medel", "sal"],
"hu": ["Tiszta beszéd", "Basszusütés", "Tér", "kicsi", "közepes", "terem"],
"ro": ["Voce clară", "Impact bas", "Spațiu", "mic", "mediu", "sală"],
}
for _lang in L4:
    L4[_lang] += _FX[_lang]
