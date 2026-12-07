# Bluetooth Auto

App per autoradio Android (display orizzontale) che riunisce in una sola interfaccia
moderna:

- **Musica su Bluetooth** — riproduce i brani del dispositivo (MediaStore) e li manda
  all'impianto collegato in A2DP, con coda, ricerca nella traccia, volume e spettro.
- **Chiamate su Bluetooth** — tastierino, ultime chiamate e rubrica; la chiamata parte
  dal vivavoce Bluetooth quando l'auto e' collegata.
- **Secondo piano** — la musica continua quando usi altre app o spegni lo schermo, e si
  comporta bene con gli **audio di WhatsApp** e delle altre app: pausa, abbassamento del
  volume o ripresa automatica, a scelta.
- **Dispositivi e diagnostica** — elenco degli associati con lo stato A2DP e viva voce,
  uscita audio scelta, impostazioni Bluetooth e un report di diagnostica condivisibile.

![Anteprima](anteprima.png)

L'anteprima e' un rendering 1:1 dell'interfaccia (stesse coordinate e colori di
`AutoView.java`), generata da CI a partire da `anteprima.svg`.

## Interfaccia

Disegnata interamente su `Canvas` nello spazio di progetto 1024x600 e scalata sul
display reale, con:

- barra in alto: casa (torna al launcher), Bluetooth, nome app, pillola del dispositivo
  collegato (pallino verde / grigio), freccia indietro (chiude l'app, la musica continua),
  ingranaggio impostazioni Bluetooth, tavolozza tema, orologio
- colonna a sinistra con 4 pagine: **Musica**, **Chiamate**, **Bluetooth**, **Audio**
- **Musica**: copertina animata, titolo, artista, album, sorgente (Bluetooth /
  altoparlante), barra di avanzamento trascinabile, precedente / play / successivo,
  casuale, ripeti, spettro animato e coda dei brani (scorri con il dito)
- **Chiamate**: tastierino completo (1-9, *, 0, #), numero, cancella, pulsante verde
  CHIAMA, elenco **Recenti** / **Rubrica** con tocco per chiamare
- **Bluetooth**: dispositivo collegato con badge A2DP / HFP, elenco degli associati
  (tocco per collegare o scollegare), impostazioni, attivazione e diagnostica
- **Audio**: uscita audio, chiamate su Bluetooth, pausa o abbassamento del volume per
  gli audio di altre app, ripresa dopo l'audio, spettro, tema e volume di sistema
- lettore in basso sempre visibile: copertina, brano, precedente / play / successivo,
  avanzamento, volume
- 10 temi colore scelti da un pannello con l'anteprima dei colori: **Blu** (predefinito),
  Rosso, Arancione, Ambra, Giallo, Verde, Ciano, Viola, Magenta, Acciaio
- impostazioni e tema salvati in `SharedPreferences`

## Musica e secondo piano

`Player.java` tiene un unico lettore per tutto il processo e `PlaybackService.java` lo
manda in primo piano con la notifica e la `MediaSession`: cosi' la musica continua con
lo schermo spento, con un'altra app aperta e con i comandi del volante. Quando WhatsApp
o un'altra app prende l'audio, l'app reagisce secondo le impostazioni:

| Impostazione | Effetto |
| --- | --- |
| Pausa per gli audio di WhatsApp | la musica si ferma durante l'audio altrui |
| Abbassa il volume invece | il volume scende al 25% invece di fermarsi |
| Riprendi dopo l'audio | la musica riparte quando l'altra app ha finito |

Per l'audio servono i permessi **file audio** (Android 13+) e **notifiche**; senza il
permesso dei file la pagina Musica mostra un avviso e nessun brano.

Se la musica non parte, l'app mostra il motivo in un avviso in basso ("Lettore audio
non disponibile", "Brano non riproducibile", "Riproduzione senza fuoco audio"): su alcune
testate l'app radio di sistema tiene il fuoco audio, quindi Bluetooth Auto riproduce
comunque senza fuoco e si ferma solo quando un'altra app prende davvero l'audio.

## Chiamate

L'app compone il numero con `ACTION_CALL` e, se l'opzione **Chiamate su Bluetooth** e'
attiva e c'e' un vivavoce collegato, instrada l'audio della chiamata su Bluetooth
(`setCommunicationDevice` su Android 12+, `startBluetoothSco` sulle versioni precedenti).

Android **non permette alle app di terze parti** di gestire direttamente il profilo
vivavoce (HFP): la telefonata la gestisce il telefono, l'auto fa da vivavoce. Per lo
stesso motivo il collegamento di un dispositivo associato puo' essere rifiutato dal
sistema: in quel caso l'app apre **Impostazioni Bluetooth**, dove il collegamento
funziona sempre. L'elenco associati, lo stato A2DP / HFP e l'uscita audio sono invece
letti davvero dal sistema.

## Diagnostica

**Bluetooth -> Diagnostica** (o la pagina Audio) produce un report con: versione Android
e modello, stato dell'adattatore, dispositivi associati con stato dei profili, uscite
audio disponibili, volume e modo audio, permessi. Il pulsante **Condividi** manda il testo
allo sviluppatore, che con quei dati adatta l'app a un'autoradio specifica.

Che cosa significa quello che mostra:

- `n/d` — la testata non espone quel dato all'app (vedi sotto); non vuol dire "spento".
- **Uscite audio** — tutti gli altoparlanti e le uscite Bluetooth che il sistema riporta.
- **Profili all'app** — se A2DP e viva voce sono disponibili per l'app.
- **Canale chiamate Bluetooth** — se esiste un'uscita Bluetooth per le telefonate.

## Testate come autoradio (RK3326 / `auto_rk`)

Su alcune testate Android (per esempio `auto_rk_t20`) il Bluetooth **non e' esposto
all'app come A2DP o viva voce**: lo gestisce il firmware e l'app vede solo l'uscita
audio (l'altoparlante, cioe' l'amplificatore dell'autoradio). In questo caso:

- lo stato dei dispositivi associati resta `n/d`; l'elenco, il nome e l'indirizzo sono
  comunque letti dal sistema;
- la pillola in alto mostra il dispositivo collegato, altrimenti "N associati" (ambra);
- l'uscita audio e' l'altoparlante dell'autoradio e la musica passa da li';
- il collegamento delle auto si fa da **Impostazioni Bluetooth** (tasto ingranaggio);
- per le telefonate l'app compone il numero, ma se il canale Bluetooth per le chiamate
  non c'e' la chiamata resta sull'altoparlante dell'autoradio.

## Build e APK

L'APK viene compilato da GitHub Actions (`.github/workflows/build-apk.yml`) ad ogni push
su `main` e pubblicato come asset della release `build-N`:

- `BluetoothAuto-debug.apk` — firmato con la chiave di debug, installabile
  direttamente sull'autoradio (Impostazioni > Sicurezza > Origini sconosciute).
- `BluetoothAuto-release-unsigned.apk` — da firmare con la propria chiave se serve una
  firma stabile per gli aggiornamenti.

L'APK e' anche scaricabile dalla sezione Actions (artifact `BluetoothAuto-apk`).

## Comandi

| Elemento | Azione |
| --- | --- |
| casa (in alto a sinistra) | torna al launcher dell'autoradio |
| freccia indietro (in alto a destra) | chiude l'app; la musica continua in secondo piano |
| pillola del dispositivo | stato dei dispositivi; tocco per Impostazioni Bluetooth |
| ingranaggio | apre le impostazioni Bluetooth di sistema |
| tavolozza | apre il pannello dei temi (10 colori) |
| colonna a sinistra | cambia pagina |
| copertina / titolo | brano in riproduzione |
| barra di avanzamento | trascina per cercare nel brano |
| triangoli piccoli | brano precedente / successivo |
| cerchio centrale | riproduci / pausa |
| casuale / ripeti | ordine casuale, ripete la coda |
| coda a destra | tocca un brano per riprodurlo, scorri per la lista |
| tastierino | compone il numero, CHIAMA avvia la chiamata (sull'autoradio se il canale Bluetooth manca) |
| Recenti / Rubrica | elenco chiamate o contatti, tocco per chiamare |
| elenco dispositivi | tocco per collegare o scollegare |
| Impostazioni Bluetooth | apre la schermata di sistema |
| Diagnostica | report condivisibile |
| pagina Audio | uscita audio, comportamento in secondo piano, tema, volume |
| volume in basso | trascina per il volume di sistema |
