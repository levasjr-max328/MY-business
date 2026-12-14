package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BiasharaStrings
import com.example.ui.theme.EmeraldPrimary

@Composable
fun PrivacyPolicyScreen(strings: BiasharaStrings) {
    val sections = if (strings.isSwahili) {
        listOf(
            "1. Taarifa Tunazokusanya" to "Biashara Yangu inakusanya jina lako kamili, jina la biashara, namba ya simu (kwa ajili ya kuingia pekee), barua pepe ya urejeshaji (si lazima), na rekodi za biashara unazoingiza (mapato, gharama, mtaji, mali na madeni).",
            "2. Usalama wa PIN na Akaunti" to "PIN yako ya tarakimu 6 haionyeshwi kama namba kwenye skrini na haihifadhiwi kwenye kumbukumbu za makosa (logs). Baada ya majaribio 5 yasiyo sahihi, kuingia kunafungwa kwa dakika 15 kulinda akaunti yako.",
            "3. Muunganisho wa Malipo (ClickPesa)" to "Unapounganisha namba za malipo za M-Pesa, Mixx by Yas, Airtel Money, HaloPesa au Benki, funguo za siri za API hazihifadhiwi kwenye simu yako. Miamala iliyotumwa kupitia webhook inakaguliwa kwa HMAC-SHA256.",
            "4. Haki Zako na Kufuta Data" to "Data zako zote ni mali yako. Unaweza kuhamisha nakala ya data zako (CSV/PDF) au kufuta akaunti na data zako zote wakati wowote kupitia Mipangilio."
        )
    } else {
        listOf(
            "1. Data We Collect" to "Biashara Yangu collects your full name, business name, phone number (used solely as your sign-in username), optional recovery email, and the business records you enter (income, expenses, capital, assets, and liabilities).",
            "2. PIN & Account Security" to "Your 6-digit PIN is always masked as dots on screen and never written to diagnostic logs. After 5 incorrect attempts, sign-in locks automatically for 15 minutes to protect your account.",
            "3. Payment Integrations (ClickPesa)" to "When you link M-Pesa, Mixx by Yas, Airtel Money, HaloPesa, or Bank accounts, API secrets are never stored on your device. Incoming webhooks are verified server-side using HMAC-SHA256.",
            "4. Your Rights & Data Deletion" to "You own your data. You can export your records (CSV/PDF) or permanently delete your account and business records at any time inside Settings."
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldPrimary)
                Text(strings.privacyPolicy, style = MaterialTheme.typography.headlineSmall)
            }
        }
        sections.forEach { (title, body) ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
