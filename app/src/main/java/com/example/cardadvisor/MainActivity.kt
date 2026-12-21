
package com.example.cardadvisor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cardadvisor.engine.GameEngines
import com.example.cardadvisor.engine.GameMode
import com.example.cardadvisor.voice.VoiceAnnouncer

class MainActivity : ComponentActivity() {

    private lateinit var announcer: VoiceAnnouncer

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        announcer = VoiceAnnouncer(this)

        setContent {

            MaterialTheme {

                var mode by remember {
                    mutableStateOf(GameMode.CN_MAHJONG)
                }

                var fastVoice by remember {
                    mutableStateOf(false)
                }

                var inputRiver by remember {
                    mutableStateOf(false)
                }

                var hasRiichi by remember {
                    mutableStateOf(false)
                }

                var tick by remember {
                    mutableIntStateOf(0)
                }

                val tileSize = GameEngines.tileCount

                val hand = remember {
                    IntArray(tileSize)
                }

                val river = remember {
                    IntArray(tileSize)
                }

                val ddzPlayed = remember {

                    mutableStateMapOf<String, Int>().apply {

                        GameEngines.ddzInit.keys.forEach {
                            put(it, 0)
                        }
                    }
                }

                var heroInput by remember {
                    mutableStateOf("As Kh")
                }

                var boardInput by remember {
                    mutableStateOf("")
                }

                var players by remember {
                    mutableStateOf("6")
                }

                var pot by remember {
                    mutableStateOf("100")
                }

                var toCall by remember {
                    mutableStateOf("20")
                }

                var adviceText by remember {
                    mutableStateOf("请选择牌面并点击分析播报。")
                }

                var lastSpoken by remember {
                    mutableStateOf("")
                }

                // 统一语音播报
                fun runVoice(
                    full: String,
                    short: String
                ) {

                    val msg = if (fastVoice) {
                        short
                    } else {
                        full
                    }

                    lastSpoken = msg

                    adviceText = full

                    announcer.speak(
                        msg,
                        fastVoice
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {

                    // =========================
                    // 游戏模式选择
                    // =========================

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {

                        items(GameMode.entries) { m ->

                            FilterChip(
                                selected = mode == m,

                                onClick = {
                                    mode = m
                                },

                                label = {
                                    Text(m.label)
                                }
                            )
                        }
                    }

                    Spacer(
                        Modifier.height(8.dp)
                    )

                    // =========================
                    // 建议播报区域
                    // =========================

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Column(
                            Modifier.padding(12.dp)
                        ) {

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Spacer(
                                    Modifier.weight(1f)
                                )

                                Checkbox(
                                    checked = fastVoice,

                                    onCheckedChange = {
                                        fastVoice = it
                                    }
                                )

                                Text("极速")

                                TextButton(
                                    onClick = {

                                        if (lastSpoken.isNotBlank()) {

                                            announcer.speak(
                                                lastSpoken,
                                                fastVoice
                                            )
                                        }
                                    }
                                ) {

                                    Text("重播")
                                }
                            }

                            Text(
                                adviceText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    Spacer(
                        Modifier.height(8.dp)
                    )

                    // =========================
                    // 四种游戏界面
                    // =========================

                    when (mode) {

                        // =================================
                        // 国标麻将 / 日本立直麻将
                        // =================================

                        GameMode.CN_MAHJONG,
                        GameMode.JP_MAHJONG -> {

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),

                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Button(
                                    onClick = {
                                        inputRiver = false
                                    }
                                ) {

                                    Text(
                                        "手牌(${hand.sum()})"
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        inputRiver = true
                                    }
                                ) {

                                    Text(
                                        "牌河(${river.sum()})"
                                    )
                                }

                                if (mode == GameMode.JP_MAHJONG) {

                                    Checkbox(
                                        checked = hasRiichi,

                                        onCheckedChange = {
                                            hasRiichi = it
                                        }
                                    )

                                    Text("立直")
                                }
                            }

                            // 麻将牌录入区域

                            key(tick, inputRiver) {

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(7),

                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 8.dp),

                                    verticalArrangement = Arrangement.spacedBy(4.dp),

                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {

                                    itemsIndexed(
                                        GameEngines.tileNames
                                    ) { idx, name ->

                                        val arr = if (inputRiver) {
                                            river
                                        } else {
                                            hand
                                        }

                                        OutlinedButton(

                                            onClick = {

                                                val current = arr[idx]

                                                val maxAllowed = if (inputRiver) {

                                                    // 扣除已录入手牌
                                                    (4 - hand[idx]).coerceAtLeast(0)

                                                } else {

                                                    // 同一种牌最多4张
                                                    val tileLimit =
                                                        (4 - river[idx]).coerceAtLeast(0)

                                                    // 手牌总数最多14张
                                                    val handLimit =
                                                        (
                                                            14 -
                                                            (hand.sum() - hand[idx])
                                                        ).coerceAtLeast(0)

                                                    minOf(
                                                        tileLimit,
                                                        handLimit
                                                    )
                                                }

                                                // 循环录入数量
                                                arr[idx] = if (
                                                    current >= maxAllowed
                                                ) {
                                                    0
                                                } else {
                                                    current + 1
                                                }

                                                tick++
                                            },

                                            contentPadding = PaddingValues(2.dp)

                                        ) {

                                            Text(
                                                "$name\n${arr[idx]}"
                                            )
                                        }
                                    }
                                }
                            }

                            Button(

                                modifier = Modifier.fillMaxWidth(),

                                onClick = {

                                    val (full, short) =
                                        GameEngines.analyzeMahjong(
                                            mode,
                                            hand,
                                            river,
                                            hasRiichi
                                        )

                                    runVoice(
                                        full,
                                        short
                                    )
                                }

                            ) {

                                Text("分析并语音播报")
                            }
                        }

                        // =================================
                        // 斗地主
                        // =================================

                        GameMode.DOUDIZHU -> {

                            LazyVerticalGrid(

                                columns = GridCells.Fixed(5),

                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 8.dp),

                                verticalArrangement = Arrangement.spacedBy(6.dp),

                                horizontalArrangement = Arrangement.spacedBy(6.dp)

                            ) {

                                items(GameEngines.ddzRanks) { r ->

                                    val maxCnt =
                                        GameEngines.ddzInit[r] ?: 4

                                    val used =
                                        ddzPlayed[r] ?: 0

                                    OutlinedButton(

                                        onClick = {

                                            ddzPlayed[r] =
                                                (used + 1) % (maxCnt + 1)
                                        }

                                    ) {

                                        Text(
                                            "$r\n剩${maxCnt - used}"
                                        )
                                    }
                                }
                            }

                            Button(

                                modifier = Modifier.fillMaxWidth(),

                                onClick = {

                                    val (full, short) =
                                        GameEngines.analyzeDoudizhu(
                                            ddzPlayed
                                        )

                                    runVoice(
                                        full,
                                        short
                                    )
                                }

                            ) {

                                Text("记牌预警并播报")
                            }
                        }

                        // =================================
                        // 德州扑克
                        // =================================

                        GameMode.HOLDEM -> {

                            Column(

                                modifier = Modifier.weight(1f),

                                verticalArrangement = Arrangement.spacedBy(8.dp)

                            ) {

                                OutlinedTextField(

                                    value = heroInput,

                                    onValueChange = {
                                        heroInput = it
                                    },

                                    label = {
                                        Text("底牌 (如 As Kh)")
                                    },

                                    modifier = Modifier.fillMaxWidth(),

                                    singleLine = true
                                )

                                OutlinedTextField(

                                    value = boardInput,

                                    onValueChange = {
                                        boardInput = it
                                    },

                                    label = {
                                        Text("公共牌 (可空)")
                                    },

                                    modifier = Modifier.fillMaxWidth(),

                                    singleLine = true
                                )

                                Row(

                                    horizontalArrangement = Arrangement.spacedBy(6.dp)

                                ) {

                                    OutlinedTextField(

                                        value = players,

                                        onValueChange = {
                                            players = it
                                        },

                                        label = {
                                            Text("人数")
                                        },

                                        modifier = Modifier.weight(1f),

                                        singleLine = true
                                    )

                                    OutlinedTextField(

                                        value = pot,

                                        onValueChange = {
                                            pot = it
                                        },

                                        label = {
                                            Text("底池")
                                        },

                                        modifier = Modifier.weight(1f),

                                        singleLine = true
                                    )

                                    OutlinedTextField(

                                        value = toCall,

                                        onValueChange = {
                                            toCall = it
                                        },

                                        label = {
                                            Text("跟注")
                                        },

                                        modifier = Modifier.weight(1f),

                                        singleLine = true
                                    )
                                }
                            }

                            Button(

                                modifier = Modifier.fillMaxWidth(),

                                onClick = {

                                    val (full, short) =
                                        GameEngines.analyzeHoldem(

                                            heroInput,

                                            boardInput,

                                            players.toIntOrNull() ?: 6,

                                            pot.toDoubleOrNull() ?: 100.0,

                                            toCall.toDoubleOrNull() ?: 0.0
                                        )

                                    runVoice(
                                        full,
                                        short
                                    )
                                }

                            ) {

                                Text("蒙特卡洛测算并播报")
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {

        announcer.shutdown()

        super.onDestroy()
    }
}
