> Traduzione italiana di [docs/firmware-updates.md](../firmware-updates.md). In caso di differenze fa fede la pagina in inglese.

# Dopo un aggiornamento del firmware

[Torna al README](../../README.it.md#dopo-un-aggiornamento-del-firmware)

Un aggiornamento si installa sopra il sistema ripulito: i pacchetti dell'elenco tornano, la Home passa al launcher
originale e compaiono nuove app preinstallate che nessun elenco cita. Nient'altro se ne accorge, quindi confronta la
TV con l'elenco che hai applicato.

## Riapri l'ADB, poi controlla

Il controllo e `--fix` raggiungono la TV con l'ADB di rete. Se hai chiuso l'ADB come descrive
[L'accesso ADB non è un buco di sicurezza?](faq.md#laccesso-adb-non-è-un-buco-di-sicurezza), riaprilo prima: debug USB, e
debug di rete / ADB se la TV lo ha, di nuovo attivi come al passo 1 dell'[Avvio rapido](../../README.it.md#avvio-rapido).
Su una TV la cui porta 5555 si apre solo con il debug wireless, attiva anche quello e abbinala di nuovo con l'`adb`
originale. Da lì vanno bene entrambe le strade: `adb tcpip 5555`, come in [Fai da te](../../README.it.md#fai-da-te), che di
solito dura solo fino al riavvio della TV, oppure tenere chiusa la 5555 e controllare tramite il canale abbinato, che
descrive il paragrafo dopo il comando qui sotto.
La chiusura ha revocato l'autorizzazione di questo computer, quindi la strada della 5555 chiede «Consentire il debug
USB?» sulla TV quando il controllo si collega, mentre quella abbinata non chiede nulla: il codice lo hai inserito
all'abbinamento. Finché l'ADB è chiuso, il controllo può dire solo «impossibile raggiungere la TV», anche con la TV
accesa e `TV_HOST` giusto. Chiudi l'ADB allo stesso modo quando hai finito. Con l'ADB aperto:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<la tua tv>/debloat.txt
```

Su Windows lo stesso comando è `tools\venv\Scripts\python.exe -I tools\check.py <elenco>`.

Una TV che offre solo il debug wireless non ha bisogno per niente della porta in chiaro: lascia fuori `adb tcpip 5555`,
punta `TV_ADB_BINARY` allo stesso `adb` di platform-tools e `TV_HOST` alla porta di connessione del debug wireless, e il
controllo passa dal canale già abbinato, senza nulla in ascolto sulla 5555 e senza la richiesta «Consentire il debug
USB?» da accettare ([tools/native-adb.md](../../tools/native-adb.md), in inglese). Rileggi quella porta prima di ogni
esecuzione, perché cambia ogni volta che il debug wireless viene spento e riacceso.

## Codici di uscita e un controllo settimanale

Esce con `0` quando la TV corrisponde ancora all'elenco, `1` quando qualcosa si è discostato e `2` quando non è
riuscito a controllare affatto: la TV non ha risposto, nessuno ha accettato in tempo la richiesta «Consentire il debug
USB?», il percorso dell'elenco non esiste, l'elenco disattiva i pacchetti di sistema di Android oppure, con `--fix`,
il record di ripristino di questa TV e di questo elenco non si può leggere o aggiornare (in quel caso sulla TV non
cambia nulla). Esce con 2 anche una TV che non sa dire quale app possiede la Home: `cmd package` non esiste prima di
Android 7 e, quando `dumpsys activity` non nomina nessun processo Home, l'esecuzione non ha alcun resoconto da fare e
non cambia nulla ([#795](https://github.com/Gathin23/cleanyourtv/issues/795)). Quelle TV leggono la Home da
`dumpsys activity`, la stessa riga che `tools/disable.sh` legge già, quindi una che lì nomina il suo processo Home
viene controllata come le altre. Solo l'1 è una deriva, quindi un lavoro che manda una mail solo sull'1 resta zitto
mentre il controllo non è mai partito; manda la mail su tutto tranne lo 0, oppure anche sul 2, e un lavoro settimanale
su un server di casa o su un Raspberry Pi basta per saperlo:

```bash
0 9 * * 1 cd ~/cleanyourtv && TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<la tua tv>/debloat.txt
```

`TV_HOST` si legge prima di tutto il resto: un'esecuzione che lo lascia vuoto si ferma in `tools/tv.py` con il suo
messaggio ed esce con 2, il codice di un controllo mai partito, quindi impostalo nella riga del lavoro, come sopra,
perché cron non lo eredita dalla tua shell. Un lavoro su un computer dove l'ambiente venv degli strumenti non c'è più
risponde 2 allo stesso modo, indicando la riga che lo crea.

Il lavoro ottiene una risposta solo da una TV che tiene l'ADB di rete in ascolto tra un'esecuzione e l'altra e che ha
accettato «Consentire il debug USB?» per il computer che lo esegue con «Consenti sempre da questo computer» spuntato:
senza la spunta la TV lo richiede a ogni esecuzione, e se non c'è nessuno ad accettare, l'esecuzione esce con 2. Una
porta lasciata in ascolto è quella che
[L'accesso ADB non è un buco di sicurezza?](faq.md#laccesso-adb-non-è-un-buco-di-sicurezza) dice di chiudere,
perché qualunque dispositivo in rete può raggiungerla. Con l'ADB chiuso come descritto lì, ogni
esecuzione esce con 2: dopo un aggiornamento fai invece il controllo a mano, con l'ADB riaperto come sopra.

## Rimettere a posto con `--fix`

`--fix` riapplica l'elenco a ciò che si è discostato: riporta la Home al launcher che l'elenco non disattiva (passa un
pacchetto come secondo argomento se usi un fork), poi disattiva i pacchetti dell'elenco che sono tornati e rilegge la
TV per confermare entrambe le cose. Non scrive mai un record di ripristino suo, perché solo il record della prima
esecuzione conserva lo stato di prima della pulizia. Quando ce n'è uno, `--fix` prima gli aggiunge ciò che aggiungerebbe
una seconda esecuzione di `tools/disable.sh` (i nomi che l'elenco ha guadagnato, e un pacchetto che allora non era
installato e ora è installato e attivo), così `tools/restore.sh` riporta comunque la TV allo stato originale. La Home si
sistema per prima; se non resta nessun launcher a prenderla, `--fix` non cambia nulla e lo dice. Lo
dice anche quando il launcher che si aspetta sulla Home è installato ma non risponde a nessuna attività
HOME, che è l'aspetto di un launcher disattivato: spostare la Home su un altro launcher che risponde
ancora lascerebbe il controllo successivo a segnalare la stessa deriva, quindi `--fix` stampa il
pacchetto da riattivare (`pm enable --user 0 com.gathin.tvhome`) o indica
`launcher/build-and-install.sh`, e non disattiva nulla.

Esegue gli stessi controlli di sicurezza di `tools/disable.sh` prima di disattivare qualsiasi cosa, perché un
aggiornamento è il momento in cui tornano a contare: lascia attivo setupwraith finché la rete Wi-Fi salvata gli
appartiene (`FORCE_SETUPWRAITH=1` su Ethernet), lascia attivi i pacchetti sotto gli ingressi HDMI/AV (`TVINPUT_ALLOW=1`
se li vuoi davvero spenti), lascia attive le app con cui la TV apre i suoi ingressi e le Impostazioni
(`HANDLERS_ALLOW=1`), e non porta mai la Home su una `FallbackHome` del produttore né su un'app di collaudo di
fabbrica.
Ogni pacchetto che lascia attivo viene indicato con il motivo e fa uscire con 1, perché la TV non è tornata all'elenco
finché non te ne occupi a mano.

## Quando il launcher originale resta la Home di proposito

Con `stock_home_redirect` il launcher originale può restare la Home di proposito: l'elenco lo lascia fuori, lo script
di installazione è stato lanciato con `STOCK_LAUNCHER=none`, Android lo tiene come Home e `HomeKeyService` manda la sua
schermata Home a questo launcher. Sul Chromecast con Google TV 4K quell'impostazione corrisponde al file
`debloat-keep-cast.txt` della cartella, non al suo `debloat.txt`, che disattiva setupwraith e la coppia di salvaschermo
che l'impostazione con reindirizzamento tiene. Sull'Acer AR55AR2851UDPRO è il `debloat.txt` della cartella. Controlla
quegli elenchi con il launcher originale come secondo argomento. Senza, il controllo si aspetta `com.gathin.tvhome` sulla
Home, quindi ogni esecuzione segnala la Home come deriva, e `--fix` prova a spostarla lì, cosa che quelle TV non
mantengono:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/google-chromecast-gtv-4k/debloat-keep-cast.txt com.google.android.apps.tv.launcherx
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/acer-ar55ar2851udpro/debloat.txt com.google.android.tvlauncher
```

Lascia fuori l'argomento dove il launcher originale deve restare spento. Dove lo script di installazione lo disattiva,
come con il `debloat.txt` del Chromecast e l'elenco dell'XGIMI MoGo 3 Pro (lì il reindirizzamento copre soltanto i
firmware che lo riaccendono), il launcher originale sulla Home è una deriva, e nominarlo come secondo argomento la
nasconderebbe. Dove lo disattiva l'elenco stesso, come quello dell'XGIMI MoGo 4, `check.py` rifiuta quell'argomento
con uscita 2 e non controlla nulla: un launcher che l'elenco disattiva non può essere quello su cui la Home resta.

## Elenchi che disattivano il servizio di aggiornamento

Gli elenchi che disattivano anche il servizio di aggiornamento non ricevono nessun aggiornamento. Per installarne uno,
riattiva il servizio sulla TV, lascia che aggiorni, esegui `check.py --fix` e disattiva di nuovo il servizio.

## Quando l'aggiornamento non parte

Tutto quanto sopra dà per scontato che l'aggiornamento si installi. C'è un caso in cui non succede: la TV lo scarica,
si riavvia e non si riaccende.

Una segnalazione così, [#4619](https://github.com/Gathin23/cleanyourtv/issues/4619), su uno Xiaomi TV S Pro 100 Mini
LED 2025 (MiTV-MFFU0, `finch`, firmware cinese `OS3.0.115.0.UFFMATV`, HyperOS 3) ripulito con
`examples/xiaomi-mitv-mffu0/debloat.txt`, un elenco che lascia attivo il servizio di aggiornamento: l'OTA a HyperOS 4
non è partita e la TV è tornata solo dopo aver cancellato i dati utente dalla recovery. La strada del proprietario, e
la parte da mettere in conto, è un ripristino di fabbrica *prima* dell'aggiornamento: avvia la TV, ripristinala, poi
aggiorna, e l'aggiornamento è andato a termine.

La segnalazione non nomina nessun pacchetto e non porta log, quindi qui non si dice quale riga di un elenco l'abbia
causato, né che l'abbia causato un elenco. Un `pm list packages` e il `logcat` di una TV che si comporta così sono il
dato che risponde, e l'issue è il posto dove metterli.

Un ripristino di fabbrica costa la pulizia oltre ai dati: tornano tutti i pacchetti, e un launcher installato da
questo repo sparisce con loro, quindi va reinstallato e l'elenco riapplicato. Su questa TV significa anche
ricompilarlo con l'application id della allowlist che descrive l'intestazione della cartella. Dove la TV risponde
ancora via ADB dopo un aggiornamento fallito, `tools/restore.sh <elenco>` riporta il sistema indietro senza il menu di
recovery, come descrive [la pagina del ripristino](restore.md).

## Una versione di Android più recente

La pulizia non cambia la versione: `tools/disable.sh` disattiva solo pacchetti e il launcher è un APK, quindi la TV
resta sulla versione di Android che il suo firmware porta. Chi chiede se la TV può passare ad Android 8 o 9
([#4625](https://github.com/Gathin23/cleanyourtv/issues/4625), un Realtek ATV su 7.1.1) sta chiedendo un firmware che
il produttore deve pubblicare per quel modello esatto, e quello che chiedono la pagina di supporto o lo strumento di
aggiornamento del produttore sono il modello e la stringa di build, che `tools/tv.py --probe` stampa. Nulla in questo
repository flasha un firmware, e un elenco lascia in pace il servizio di aggiornamento salvo che la sua intestazione
dica il contrario, quindi una TV che riceve ancora aggiornamenti li prende come sempre (vedi sopra).

Su una TV precedente ad Android 8.0 (API 26) il launcher non si può installare affatto - il `minSdk` dell'APK è un
limite di compilazione, non un'impostazione - mentre gli elenchi valgono ancora dove il firmware permette alla shell
di disattivare i pacchetti. Il punto `INSTALL_FAILED_OLDER_SDK` della [Risoluzione dei problemi](../TROUBLESHOOTING.md)
ha i due numeri da leggere prima di cambiare qualcosa.

## Quando lo strumento di aggiornamento dice che il sistema è aggiornato

«Aggiornato» è quello che il produttore ha offerto a quella TV, non la build più recente su cui gira un'altra unità
dello stesso modello, quindi due TV possono stare su build diverse e a entrambe viene detto che non c'è nulla da
installare. Una cartella qui lo registra: [`examples/xiaomi-mitv-moor2`](../../examples/xiaomi-mitv-moor2/debloat.txt)
contiene lo stesso MiTV-MOOR2 (venom, MediaTek) su `RTM5.220609.003.2674` e, come quarta unità, sulla più vecchia
`RTM5.220609.003.1917`, dove l'elenco è andato avanti senza modifiche e tre delle sue righe sono state saltate perché
quella build non porta quei pacchetti. [#4760](https://github.com/Gathin23/cleanyourtv/issues/4760) è un proprietario
di quel modello rimasto su `.1917` per uno strumento di aggiornamento che dichiara il software aggiornato.

Nulla qui cambia quale build viene offerta a una TV: un elenco disattiva solo pacchetti, quindi un'unità che il
produttore non ha aggiornato non aspetta niente da questa pagina. Quello che vale la pena mandare sono il modello, il
nome in codice e la build, che `tools/tv.py --probe` stampa come `ro.product.model`, `ro.product.device` e
`ro.build.display.id`: gli stessi tre che chiedono la pagina di supporto e lo strumento di aggiornamento del
produttore, e gli stessi tre che servono a una nota per un'altra unità dello stesso modello.
