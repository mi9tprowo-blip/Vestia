package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

/**
 * In-app Privacy Policy & Data Safety disclosure sheet compliant with Google Play policies.
 */
@Composable
fun PrivacyPolicySheetContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(bottom = 32.dp)
            .testTag("privacy_policy_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = AtelierSage,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = "TRASPARENZA & SICUREZZA DATI",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Informativa Privacy Vestia",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ArchitecturalInk
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(6.dp),
            color = ChampagneMist,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            Text(
                text = "Vestia applica il principio Privacy-First: le fotografie dei suoi capi e la sua immagine intera restano salvate esclusivamente nella memoria privata del dispositivo e non vengono mai vendute o condivise con terze parti pubblicitarie.",
                style = MaterialTheme.typography.bodySmall,
                color = ArchitecturalInk,
                modifier = Modifier.padding(12.dp)
            )
        }

        HorizontalDivider(color = PaleGoldHairline)

        PrivacySection(
            title = "1. Autenticazione Google & Profilo",
            body = "Utilizziamo Google Sign-In (Firebase Authentication) per identificare il suo account tramite nome, email e UID. Questi dati servono solo ad associare le preferenze di stile (armocromia, silhouette, citta) e le combinazioni di outfit salvate su Cloud Firestore."
        )

        PrivacySection(
            title = "2. Armadio & Foto 100% Locali",
            body = "Tutti i capi, le foto scontornate tramite ML Kit on-device, il calendario degli indossi e i backup .ZIP risiedono sul dispositivo (Room SQLite + memoria privata dell'app). Vestia utilizza il Photo Picker di Android senza richiedere accesso all'intera galleria."
        )

        PrivacySection(
            title = "3. Personal Stylist AI & Meteo",
            body = "Quando avvia volontariamente l'auto-catalogazione fotografica o la consulenza nello Stylist AI, la foto o il testo del capo vengono inviati in modo cifrato a Firebase AI Logic (Gemini) esclusivamente per generare l'analisi richiesta. Per il meteo locale inviamo solo il nome della citta selezionata a Open-Meteo (nessuna posizione GPS)."
        )

        PrivacySection(
            title = "4. Backup, Portabilita ed Eliminazione Account",
            body = "Puo esportare in qualsiasi momento una copia completa dell'armadio in formato .ZIP dalla sezione Atelier. Puo inoltre eliminare definitivamente il suo account, tutti i dati locali e tutti i documenti cloud Firestore in qualsiasi momento tramite il pulsante \"Elimina Account e Dati\" in Atelier."
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(6.dp),
            color = WarmAlabaster,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            Text(
                text = "Nessuna pubblicita comportamentale · Nessun tracciamento GPS · Comunicazioni cifrate TLS/HTTPS · App Check attivo.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = OpticalWhite,
        border = BorderStroke(0.8.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ArchitecturalInk
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
