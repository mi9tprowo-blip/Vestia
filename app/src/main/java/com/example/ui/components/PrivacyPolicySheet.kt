package com.example.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AtelierSage

/**
 * In-app Privacy Policy & Data Safety disclosure sheet compliant with Google Play policies.
 */
@Composable
fun PrivacyPolicySheetContent() {
    val colorScheme = MaterialTheme.colorScheme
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
                    color = colorScheme.secondary
                )
                Text(
                    text = "Informativa Privacy Vestia",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )
            }
        }

        VestiaCard(containerColor = colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
            Text(
                text = "Vestia applica il principio Privacy-First: le fotografie dei suoi capi e la sua immagine intera restano salvate esclusivamente nella memoria privata del dispositivo e non vengono mai vendute o condivise con terze parti pubblicitarie.",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurface,
                modifier = Modifier.padding(12.dp)
            )
        }

        HorizontalDivider(color = colorScheme.outline)

        PrivacySection(
            title = "1. Accesso Google & Profilo",
            body = "Utilizziamo l'accesso con Google per identificare il Suo account tramite nome, email e codice identificativo. Questi dati servono solo a sincronizzare le preferenze di stile (armocromia, silhouette, città) e gli outfit salvati."
        )

        PrivacySection(
            title = "2. Armadio & Foto Locali",
            body = "Tutti i capi, i ritagli automatici eseguiti sul dispositivo, il diario degli indossi e i backup .ZIP restano salvati nella memoria privata di Vestia. L'app utilizza il selettore foto di sistema senza chiedere l'accesso all'intera galleria."
        )

        PrivacySection(
            title = "3. Personal Stylist AI & Meteo",
            body = "Solo quando avvia esplicitamente l'auto-catalogazione fotografica o la consulenza nello Stylist, l'immagine o il testo richiesto vengono inviati su connessione cifrata per generare la risposta. Per le previsioni meteo inviamo solo il nome della città scelta (nessuna posizione GPS)."
        )

        PrivacySection(
            title = "4. Backup, Portabilità ed Eliminazione Account",
            body = "Può esportare in qualsiasi momento una copia completa dell'armadio in formato .ZIP dalla sezione Atelier. Può inoltre eliminare definitivamente il Suo account e tutti i dati locali e cloud tramite \"ELIMINA ACCOUNT E TUTTI I DATI\" in Atelier."
        )

        VestiaCard(containerColor = colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
            Text(
                text = "Nessuna pubblicità comportamentale · Nessun tracciamento GPS · Comunicazioni cifrate HTTPS/TLS · Protezione integrità app attiva.",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    val colorScheme = MaterialTheme.colorScheme
    VestiaCard(shape = RoundedCornerShape(8.dp)) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}
