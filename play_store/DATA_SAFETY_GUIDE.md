# Guida Pre-Pubblicazione Google Play Console — Vestia

Questa guida raccoglie le risposte esatte per compilare i moduli della **Google Play Console** e completare gli ultimi passaggi manuali esterni al codice.

---

## 1. Modulo "Sicurezza dei dati" (Data Safety)

- **L'app raccoglie o condivide uno dei tipi di dati utente richiesti?** -> **Sì**
- **Tutti i dati utente raccolti dall'app vengono criptati in transito?** -> **Sì** (HTTPS/TLS + Firebase)
- **Fornisci agli utenti un modo per richiedere l'eliminazione dei propri dati?** -> **Sì**
  - **URL eliminazione account**: inserisci l'URL della tua `privacy_policy.html` (sezione 4) dove spieghi sia la cancellazione in-app (*Atelier → Elimina Account e Tutti i Dati*) sia l'email di supporto.

### Tipi di dati raccolti (seleziona SOLO questi):
1. **Informazioni personali**
   - **Nome** -> Raccolto (Google Sign-In / profilo stile). Finalità: *Funzionalità dell'app, Gestione account*. Non condiviso con terze parti.
   - **Indirizzo email** -> Raccolto (Google Sign-In). Finalità: *Gestione account, Autenticazione*. Non condiviso con terze parti.
   - **ID utente** -> Raccolto (Firebase UID). Finalità: *Funzionalità dell'app, Gestione account*. Non condiviso con terze parti.
2. **Foto e video**
   - **Foto** -> Raccolto (solo *temporaneamente/su richiesta* quando l'utente usa Auto-Catalogazione AI o Verdetto Negozio via Firebase AI Logic; le foto del guardaroba restano in locale sul dispositivo). Finalità: *Funzionalità dell'app*. Facoltativo (l'utente può catalogare capi anche senza AI fotografica).
3. **Attività nell'app / Contenuti utente**
   - **Altri contenuti generati dagli utenti** -> Preferenze stile, combinazioni outfit salvate su Firestore, messaggi inviati allo Stylist AI. Finalità: *Funzionalità dell'app, Personalizzazione*.

### Cosa NON dichiarare (perché Vestia NON lo raccoglie):
- Posizione GPS (NO — usa solo nome città testuale)
- Contatti, SMS, Cronologia chiamate, File di sistema generici (NO — usa Photo Picker e SAF senza permessi)
- Dati finanziari / pagamenti (NO)
- Dati pubblicitari / ID pubblicità (NO)

---

## 2. Dichiarazione Permessi & Classificazione Contenuti

- **Permessi sensibili / archiviazione**: NESSUNO. Vestia usa `PickVisualMedia` / `PickMultipleVisualMedia` (Photo Picker), `CreateDocument` / `OpenDocument` (SAF) e `TakePicture` (Camera Intent), tutti zero-permission.
- **Notifiche (`POST_NOTIFICATIONS`)**: permesso runtime richiesto solo su Android 13+ in *Atelier → Abilita Notifiche*.
- **Classificazione Contenuti (IARC)**: Lifestyle / Moda, nessuna violenza, nessun gioco d'azzardo, nessuna chat pubblica fra utenti -> **PEGI 3 / Everyone**.
- **Pubblicità**: dichiara **"No, la mia app non contiene annunci"**.

---

## 3. Play App Signing & Impronte SHA-1 / SHA-256 (FONDAMENTALE)

Quando carichi il primo `.aab` (Android App Bundle) nella Google Play Console:
1. Attiva **Firma dell'app di Google Play (Play App Signing)** (predefinito).
2. Vai in **Google Play Console → Configurazione → Firma dell'app** e copia:
   - **Impronta digitale certificato SHA-1** della *Chiave di firma dell'app* (App signing key)
   - **Impronta digitale certificato SHA-256** della *Chiave di firma dell'app*
3. Apri la **Firebase Console → Impostazioni progetto → Le tue app → `com.aistudio.vestia.qrxmzk`**:
   - Aggiungi entrambi gli SHA-1 e SHA-256 di Google Play (così **Google Sign-In** funzionerà sugli utenti che scaricano dal Play Store).
   - Nella sezione **Firebase App Check**, assicurati che **Play Integrity** / **reCAPTCHA** sia configurato per la release di produzione.

---

## 4. Pubblicazione Privacy Policy (2 minuti gratuiti)

1. Apri `/play_store/privacy_policy.html` e sostituisci `support@vestia-atelier.app` con la tua email sviluppatore.
2. Pubblica il file gratuitamente su **GitHub Pages** (o Firebase Hosting / Netlify).
3. Incolla l'URL HTTPS risultante in **Google Play Console → Contenuti dell'app → Norme sulla privacy**.

---

## 5. Test Chiuso Obbligatorio (Account Sviluppatore Personale)

1. In Play Console crea una release in **Test → Test chiuso**.
2. Carica il file `.aab` di rilascio (già configurato con R8 `isMinifyEnabled = true` e `isShrinkResources = true`).
3. Crea una lista di almeno **12 tester** (consigliato 15–20 per margine di sicurezza) e condividi il link di adesione.
4. I 12 tester devono accettare e mantenere l'app installata per **14 giorni consecutivi**, provando Google Sign-In, fotocamera, manichino 3D e backup ZIP su dispositivi reali.
5. Trascorsi i 14 giorni, richiedi l'accesso alla **Produzione** dalla dashboard Play Console.
