package top.maary.basketmanager.re.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.maary.basketmanager.re.R
import top.maary.basketmanager.re.ui.components.zebraBackground

@Composable
fun GuideScreen() {
    val guideEntries = listOf(
        Triple(R.drawable.news_advice, R.string.news_choose_your_lineup_title, R.string.news_choose_your_lineup_body),
        Triple(R.drawable.news_advice, R.string.news_choose_your_tactics_title, R.string.news_choose_your_tactics_body),
        Triple(R.drawable.news_trade, R.string.news_trade_your_players_title, R.string.news_trade_your_players_body),
        Triple(R.drawable.news_info, R.string.news_sign_free_agents_title, R.string.news_sign_free_agents_body),
        Triple(R.drawable.news_info, R.string.news_look_statistics_title, R.string.news_look_statistics_body),
        Triple(R.drawable.news_info, R.string.news_play_scores_title, R.string.news_play_scores_body),
        Triple(R.drawable.news_info, R.string.news_play_calendar_title, R.string.news_play_calendar_body),
        Triple(R.drawable.news_mvp, R.string.news_per_title, R.string.news_per_body)
    )

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        itemsIndexed(guideEntries) { idx, (iconRes, titleRes, bodyRes) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(zebraBackground(idx))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(titleRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(bodyRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
        }
    }
}
