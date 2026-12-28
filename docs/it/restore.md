> Traduzione italiana di [docs/restore.md](../restore.md). In caso di differenze fa fede la pagina in inglese.

# Ripristinare la TV

[Torna al README](../../README.it.md#ripristinare-il-launcher-e-le-app-originali)

Conserva l'elenco che hai applicato. Una riga rimette la TV com'era:

```bash
TV_HOST=192.168.1.50 tools/restore.sh examples/<la tua tv>/debloat.txt                                    # Android TV
TV_HOST=192.168.1.50 tools/restore.sh examples/<la tua tv>/debloat.txt com.google.android.apps.tv.launcherx  # Google TV
```

Su Windows lo stesso ripristino è:

```powershell
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost 192.168.1.50 examples\<la tua tv>\debloat.txt
```

e su Google TV la chiamata prende dopo l'elenco anche il launcher originale, `-Stock
com.google.android.apps.tv.launcherx`. `TV_HOST=... tools/restore.sh` non funziona in PowerShell: imposta una
variabile e poi chiama un programma che Windows non ha.

## Cosa contiene il record

Prima di cambiare qualcosa, `tools/disable.sh` annota com'era la TV:

- per ogni pacchetto dell'elenco, se era attivo, già disattivato o non installato;
- quale componente deteneva la Home;
- le tre velocità di animazione.

Quel record sta in `~/.cleanyourtv/`, un file per ogni TV e per ogni elenco.

- Il file prende il nome dall'indirizzo con cui è stata raggiunta la TV, quindi è `TV_HOST` a scegliere il record:
  un'esecuzione senza `TV_HOST` si ferma con il messaggio di tv.py e non manda nulla alla TV, invece di ripiegare
  sull'intero elenco per un record che non sa nominare.
- Anche l'elenco fa parte del nome: gli otto caratteri dopo l'indirizzo sono un hash del percorso dell'elenco,
  risolto prima, quindi `examples/x/debloat.txt`, `./examples/x/debloat.txt` da quella cartella e un link simbolico
  al file arrivano tutti allo stesso record. Una copia dell'elenco - una che tieni accanto ai tuoi appunti, un
  secondo checkout - è un file diverso, con un nome suo: il ripristino da lì non trova alcun record, dice
  `no recovery record for this TV and list` mentre il record dell'originale della copia sta in `~/.cleanyourtv/`, e
  prende la via senza record qui sotto, che riattiva ogni pacchetto dell'elenco, compresi quelli che avevi
  disattivato tu. Fai il ripristino con il file che hai applicato, nel checkout da cui hai ripulito la TV.
- Lo stesso file può anche dare due hash. Un hard link, o lo stesso elenco scritto con altre maiuscole su un disco
  che le ignora (macOS, di default), è un solo file raggiunto da un percorso che dà un hash diverso: l'esecuzione
  trova il record preso per quel file e stampa quale ha usato (`using <record>, the record taken for this list
  under another spelling of its path`) invece di ripiegare sull'intero elenco.
- Due record che nominano entrambi questa TV e questo elenco non vengono scelti: l'esecuzione stampa entrambi i
  percorsi e si ferma prima che qualcosa raggiunga la TV (`this TV and list have two recovery records:`, poi
  `Nothing was changed on the TV`). Sono il nome più vecchio per questo indirizzo accanto a quello attuale, oppure
  due grafie dell'elenco che hanno scritto un record a testa prima che esistesse la ricerca qui sopra, e possono
  non concordare su com'era la TV prima della pulizia: quale delle due sia questa TV non è cosa che lo script possa
  dire. Sposta da parte, deliberatamente, quello che non è lo stato di questa TV prima della pulizia, poi eseguilo
  di nuovo.
- Una seconda esecuzione dello stesso elenco conserva il primo record, senza salvargli sopra lo stato già ripulito.
- Se nel frattempo hai aggiunto pacchetti all'elenco, quell'esecuzione li aggiunge al record prima di disattivarli, e
  un pacchetto dell'elenco che allora non era installato ma ora è installato e attivo viene registrato come attivo.
- `check.py --fix` fa lo stesso prima di disattivare qualsiasi cosa.

Conserva l'elenco che hai applicato. Lo script di ripristino riesegue il record: un pacchetto che avevi disattivato
tu resta disattivato e la Home torna al componente che la deteneva.

## L'argomento del launcher originale

L'argomento del launcher originale è solo un ripiego: con un record, a riavere la Home è il launcher che la deteneva
davvero, e l'argomento si usa solo quando allora nessuno rispondeva a HOME oppure la deteneva il launcher di questo
progetto.

Il record annota anche se i launcher originali noti erano attivi, indicati nell'elenco o no, e il launcher originale
viene riattivato soltanto se lo era:

- Uno che era già spento (di fabbrica, o perché lo script di installazione lo aveva disattivato prima che applicassi
  questo elenco) resta spento, e se allora la Home era del launcher di questo progetto, la Home torna a lui.
- Un record precedente a questa nota non lo dice, quindi lo script lascia quel launcher com'è e stampa il comando
  `tools/tv.py 'pm enable <pacchetto>'` che lo riattiva.

## Senza un record

Senza un record (un'esecuzione più vecchia, un record che hai cancellato, oppure una TV raggiunta a un nuovo
indirizzo: un record è archiviato con l'indirizzo a cui è stato preso) lo script lo dice e ripiega sulla
riattivazione dell'intero elenco e sul ripristino delle velocità a `1.0`, che è ciò che faceva prima.

Un record per lo stesso elenco sotto un altro indirizzo viene nominato, con il suo file, prima che quel gruppo
parta, perché è il caso in cui il ripiego riattiva pacchetti che avevi disattivato prima della pulizia: esegui
invece il ripristino a quell'indirizzo, oppure sposta il record al nome che l'esecuzione stampa. Se l'altro
indirizzo è una seconda TV che hai pulito con lo stesso elenco, i due record sono entrambi giusti e non c'è nulla
di sbagliato.

## Vedere il batch prima che parta

Il ripristino stampa ogni comando con `$ ` mentre lo invia. Lo stesso batch si può stampare senza inviare
nulla:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/recovery.py --commands examples/<la tua tv>/debloat.txt
```

Stampa le righe `pm enable`, il `cmd package set-home-activity` che rimette la Home e le tre velocità di
animazione. Non servono né la TV né un client ADB: l'indirizzo in `TV_HOST` serve solo a dare un nome al
record, quindi senza di esso il comando si ferma e lo dice, invece di cercare sotto un nome che non può
conoscere. È anche il modo di vedere prima il ripiego senza record descritto sopra: senza un record a
quell'indirizzo il batch riattiva ogni pacchetto dell'elenco, e questo comando lo stampa e lo dice invece
di inviarlo.

## Cosa controlla il ripristino dopo

Dopo il batch, `tools/restore.sh` rilegge la TV ed esce con 1 quando il ripristino non c'è davvero: un
pacchetto che il piano riattiva ed è ancora disattivato per l'utente 0 (`Still disabled after the
restore, although the plan enables them`), oppure una Home che risolve su un componente diverso da quello
del record (`Home did not go back`). Ognuna di quelle righe finisce con il comando `tools/tv.py` che
completa a mano quel pacchetto o quella Home. Una lettura che fallisce o non nomina alcun componente dice
solo che il controllo non è potuto avvenire (`Could not check Home`), che non è la stessa cosa di un
ripristino fallito.

L'uscita 2 riguarda la riga di comando e non il ripristino: una parola che non è un elenco di debloat più
l'eventuale pacchetto del launcher originale - un flag copiato da un altro script, un secondo elenco, una
parola in più - e nulla è stato inviato alla TV.

## Un elenco applicato con `pm hide`

Tre elenchi qui si applicano con `pm hide` invece che con `pm disable-user`, perché il firmware rifiuta
quest'ultimo allo shell: [FFALCON r34a0](../../examples/ffalcon-r34a0-cn/debloat.txt),
[PPTV p34a4p](../../examples/pptv-p34a4p/debloat.txt) e
[Redmi MiTV-ANTL0](../../examples/redmi-mitv-antl0/debloat.txt). Anche l'[XGIMI H1](../devices/xgimi-h1.md)
si nasconde per lo stesso motivo, senza elenco. Su questi set il ripristino qui sopra non riporta indietro
il pacchetto: invia `pm enable`, che cambia lo stato attivo di un pacchetto e lascia nascosto quello
nascosto, e il controllo rilegge `pm list packages -d --user 0`, che non lo nomina - quindi il ripristino
può chiudersi pulito con la TV com'era. Le intestazioni di quegli elenchi lo dicono e danno il batch, con
`pm unhide` al posto di `pm enable`:

```bash
grep -vE '^\s*(#|$)' examples/<la tua tv>/debloat.txt | sed -E 's/\s+#.*$//' \
  | awk '{print "pm unhide " $1}' | TV_HOST=<ip della tv> tools/venv/bin/python -I tools/tv.py --batch
```

`pm unhide` richiede `MANAGE_USERS`, che lo shell ha fino ad Android 6 e non da 7.0: valgono quindi solo i
set più vecchi, e il resto di quel limite è nella
[Risoluzione dei problemi](../TROUBLESHOOTING.md#working-on-the-tv).

## Cosa il ripristino lascia stare

Lascia installato il nuovo launcher (toglilo da Impostazioni → App della TV se vuoi eliminarlo) e non conosce i
pacchetti che hai disattivato fuori dall'elenco. Per tornare indietro più avanti, rilancia lo script di installazione:
capisce da solo quale launcher disattivare anche quando la Home è ricaduta sul selettore di Android. Se la TV non è
raggiungibile, anche la pagina Impostazioni → App della TV può riattivare i pacchetti.

Anche lo screensaver non è nel record. Se hai scelto lo screensaver Clock
([la pagina del launcher](launcher.md)), o le note di una cartella ti hanno detto di impostarne un altro, il ripristino
lascia quella scelta com'è: il record contiene i pacchetti, il componente della Home e le tre scale di animazione, e
nessun'altra impostazione. Se dopo togli il nuovo launcher, lo screensaver nomina ancora
`com.gathin.tvhome/.ClockDream`, un'app che la TV non ha più: imposta quello che vuoi nelle impostazioni dello
screensaver della TV, oppure via ADB con `settings put secure screensaver_components <component>` e
`screensaver_default_component`. Lo stesso vale per qualunque altra cosa che hai cambiato a mano seguendo le note di
una cartella, un formato surround o le etichette personalizzate degli ingressi per esempio: resta come l'hai
impostata.
