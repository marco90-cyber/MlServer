# MlServer

Trasforma un vecchio (o nuovo) smartphone Android nel server di casa delle **MLapps**, al posto di un Raspberry Pi.
I server nuovi che serviranno si aggiungono a questa app.

## Server

- **Foto e file**: FTP e accesso dal browser con galleria; riconosce cose e testo nelle foto ricevute
  (ML Kit, in locale). È il server usato da MLFoto (porta 6235).
- **Disco di rete (WebDAV)**: il telefono, scheda SD compresa, compare come disco su Windows, Mac e Linux
  (porta 6237, stesso nome utente e password). Su Windows: `net use Z: http://IP:6237/ /user:mlapps *`.
  Windows di norma non scarica file oltre circa 50 MB da un disco WebDAV (valore `FileSizeLimitInBytes`
  del servizio WebClient).
- **Musica e video (DLNA)**: TV e VLC trovano il server da soli (porta 6238). DLNA non ha password: è spento
  di default, risponde solo alla rete locale e mostra solo le cartelle scelte nell'app (all'inizio `Music` e `Movies`).
- **Controllo remoto**: stato del telefono, rete, file, fotocamera, microfono, schermo, app, sorveglianza.
  Si usa da [MLControl](https://github.com/marco90-cyber/Mlcontrol) o dal browser (porta 8765, con chiave).
  Dal browser, «Foto e galleria» apre anche foto e file, senza un secondo accesso.
- **Avvisi e automazioni**: riconosce il blackout (spariscono insieme carica e rete di casa, Wi-Fi o USB verso il router) e avvisa MLControl dalla
  rete mobile; regole «se succede questo, fai quello» con giorni e orari, che girano sul server. Si gestiscono
  da MLControl o dal pannello web. Gli avvisi restano sul server finché MLControl non si ricollega.

- **Pannello web** (`http://indirizzo:8765`): comandi rapidi, schermo con tastiera e mouse del computer, file con
  miniature e selezione multipla, avvisi e automazioni, più server, tema e colore,
  camera con foto e registrazione, condivisione (FTP, disco di rete, TV, scheda SD). La pagina è `assets/panel.html`.

Fuori casa si usa con Tailscale: i collegamenti non sono cifrati, usarli solo su reti di cui ci si fida.

## Primo avvio

La schermata di benvenuto raccoglie tutti i permessi. Android 12 o successivo, processore a 64 bit.
Se l'Accessibilità è grigia: Info app, menu ⋮, «Consenti impostazioni con limitazioni».

## APK e firma

Ogni modifica su `main` viene compilata da GitHub Actions e pubblicata nelle Release.
Per la firma servono i Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Licenza e crediti

GPL-3.0 (vedi [LICENSE](LICENSE)). La gestione file da remoto e parte del pannello web derivano da
[Homedroid](https://github.com/sudiptacmd/homedroid) di Sudipta Goswami, GPL-3.0.
