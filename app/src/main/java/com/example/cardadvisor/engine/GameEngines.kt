
package com.example.cardadvisor.engine

import kotlin.random.Random

enum class GameMode(val label: String) {
    CN_MAHJONG("国标麻将"),
    JP_MAHJONG("日本立直麻将"),
    DOUDIZHU("斗地主"),
    HOLDEM("德州扑克")
}

object GameEngines {

    // ==============================
    // 麻将牌数据
    // ==============================

    val tileNames = listOf(
        "1万", "2万", "3万", "4万", "5万",
        "6万", "7万", "8万", "9万",

        "1条", "2条", "3条", "4条", "5条",
        "6条", "7条", "8条", "9条",

        "1筒", "2筒", "3筒", "4筒", "5筒",
        "6筒", "7筒", "8筒", "9筒",

        "东", "南", "西", "北", "中", "发", "白"
    )

    val tileCount: Int
        get() = tileNames.size

    // ==============================
    // 斗地主牌数据
    // ==============================

    val ddzRanks = listOf(
        "大王", "小王", "2", "A", "K",
        "Q", "J", "10", "9", "8",
        "7", "6", "5", "4", "3"
    )

    val ddzInit = mapOf(
        "大王" to 1,
        "小王" to 1,
        "2" to 4,
        "A" to 4,
        "K" to 4,
        "Q" to 4,
        "J" to 4,
        "10" to 4,
        "9" to 4,
        "8" to 4,
        "7" to 4,
        "6" to 4,
        "5" to 4,
        "4" to 4,
        "3" to 4
    )

    // ==============================
    // 麻将分析
    // ==============================

    fun analyzeMahjong(
        mode: GameMode,
        hand: IntArray,
        river: IntArray,
        hasRiichi: Boolean
    ): Pair<String, String> {

        val count = minOf(
            tileCount,
            hand.size,
            river.size
        )

        if (count != tileCount) {
            return "麻将牌数据长度不正确。" to "牌数据错误"
        }

        if (hand.any { it < 0 } || river.any { it < 0 }) {
            return "牌数量不能为负数。" to "牌数量错误"
        }

        if ((0 until count).any {
                hand[it] + river[it] > 4
            }) {
            return "同一种麻将牌的手牌与牌河数量不能超过4张，请检查录入。" to
                "牌数量超过限制"
        }

        if (hand.sum() > 14) {
            return "手牌数量不能超过14张。" to "手牌超过14张"
        }

        val indices = (0 until count).filter {
            hand[it] > 0
        }

        if (indices.isEmpty()) {
            return "请先录入至少1张手牌。" to "请先录入手牌"
        }

        val suitCounts = intArrayOf(
            (0 until 9).sumOf { hand[it] },
            (9 until 18).sumOf { hand[it] },
            (18 until 27).sumOf { hand[it] }
        )

        val mainSuit = suitCounts.indices.maxByOrNull {
            suitCounts[it]
        } ?: 0

        val bestIdx = indices.maxByOrNull { i ->

            val rem = (
                4 - hand[i] - river[i]
            ).coerceAtLeast(0)

            val isHonor = i >= 27

            if (mode == GameMode.JP_MAHJONG && hasRiichi) {

                val genbutsu =
                    if (river[i] > 0) 60 else 0

                val deadBonus =
                    if (rem == 0) 45 else 0

                val midDanger =
                    if (
                        !isHonor &&
                        (i % 9) in listOf(3, 4, 5) &&
                        river[i] == 0
                    ) -35 else 0

                genbutsu +
                    deadBonus +
                    midDanger -
                    hand[i] * 20

            } else {

                val suit = i / 9

                val neighbor =
                    if (
                        !isHonor &&
                        (
                            (i % 9 > 0 && hand[i - 1] > 0) ||
                            (i % 9 < 8 && hand[i + 1] > 0)
                        )
                    ) 1 else 0

                (if (isHonor) 18 else 0) +
                    (if (!isHonor && suit != mainSuit) 14 else 0) -
                    neighbor * 18 -
                    (hand[i] - 1) * 28 +
                    (
                        if (
                            rem == 1 &&
                            mode == GameMode.CN_MAHJONG
                        ) 6 else 0
                    )
            }

        } ?: indices.first()

        val name = tileNames[bestIdx]

        val rem = (
            4 - hand[bestIdx] - river[bestIdx]
        ).coerceAtLeast(0)

        return when {

            mode == GameMode.JP_MAHJONG && hasRiichi -> {

                val safe =
                    if (river[bestIdx] > 0) {
                        "现物兜牌"
                    } else {
                        "低危弃牌"
                    }

                "警告，他家已立直。简易模型建议切$name，$safe，场外剩${rem}张。"
                    to "打$name"
            }

            mode == GameMode.CN_MAHJONG -> {

                val suitName = listOf(
                    "万", "条", "筒"
                )[mainSuit]

                "国标建议打$name。主攻${suitName}子番型，场外剩${rem}张。"
                    to "打$name"
            }

            else -> {

                "简易模型建议打$name，保留搭子，场外剩${rem}张。"
                    to "打$name"
            }
        }
    }

    // ==============================
    // 斗地主分析
    // ==============================

    fun analyzeDoudizhu(
        played: Map<String, Int>
    ): Pair<String, String> {

        val remMap = ddzInit.mapValues { (key, value) ->

            val used = played[key] ?: 0

            (value - used).coerceAtLeast(0)
        }

        val kingRem =
            (remMap["大王"] ?: 0) +
            (remMap["小王"] ?: 0)

        val twoRem = remMap["2"] ?: 0

        val bombAlerts = remMap.filter { (key, value) ->

            key !in listOf("大王", "小王") &&
                value == 4

        }.keys.take(2)

        val warn = if (bombAlerts.isNotEmpty()) {

            "注意，${bombAlerts.joinToString("、")}仍有四张未出现，可能形成炸弹。"

        } else {

            "暂无四张未出现的炸弹预警。"
        }

        val full =
            "王剩${kingRem}张，2剩${twoRem}张。$warn"

        val short =
            "王剩${kingRem}，2剩${twoRem}"

        return full to short
    }

    // ==============================
    // 德州扑克分析
    // ==============================

    fun analyzeHoldem(
        heroStr: String,
        boardStr: String,
        players: Int,
        pot: Double,
        toCall: Double
    ): Pair<String, String> {

        val ranks = "23456789TJQKA"

        val suits = "shdc"

        // 支持 As、Kh、10s 等格式
        fun parse(input: String): List<Int>? {

            if (input.isBlank()) {
                return emptyList()
            }

            val tokens = input.trim().split(
                Regex("[\\s,]+")
            )

            val result = mutableListOf<Int>()

            for (token in tokens) {

                val normalized = token.uppercase()

                val rankText =
                    if (normalized.startsWith("10")) {
                        "T"
                    } else {
                        normalized.firstOrNull()?.toString() ?: ""
                    }

                val suitText =
                    normalized.lastOrNull()?.lowercaseChar()?.toString() ?: ""

                if (rankText.length != 1 || suitText.length != 1) {
                    return null
                }

                val rankIndex = ranks.indexOf(rankText[0])

                val suitIndex = suits.indexOf(suitText[0])

                if (rankIndex < 0 || suitIndex < 0) {
                    return null
                }

                result.add(rankIndex * 4 + suitIndex)
            }

            return result
        }

        val hero = parse(heroStr)

        val board = parse(boardStr)

        if (hero == null || board == null) {
            return "牌面输入格式错误，请使用 As Kh 或 10s Ah 格式。" to
                "牌面格式错误"
        }

        if (hero.size != 2) {
            return "请输入2张合法底牌，例如 As Kh。" to
                "请输入底牌"
        }

        if (board.size > 5) {
            return "公共牌最多只能输入5张。" to
                "公共牌数量错误"
        }

        if (players !in 2..9) {
            return "参与人数必须在2至9人之间。" to
                "人数错误"
        }

        if (
            !pot.isFinite() ||
            !toCall.isFinite() ||
            pot < 0.0 ||
            toCall < 0.0
        ) {
            return "底池和跟注金额必须是有效的非负数字。" to
                "金额错误"
        }

        val used = hero + board

        if (used.toSet().size != used.size) {
            return "发现重复牌，请检查底牌和公共牌。" to
                "存在重复牌"
        }

        val deck = (0 until 52).filter {
            it !in used
        }

        val missingBoard = 5 - board.size

        val opponentCards = (players - 1) * 2

        val required = missingBoard + opponentCards

        if (deck.size < required) {
            return "剩余牌数不足，无法完成模拟。" to
                "牌库不足"
        }

        // 蒙特卡洛模拟次数
        val trials = 1200

        var totalEquity = 0.0

        repeat(trials) {

            val pool = deck.toMutableList()

            // Fisher-Yates 洗牌
            for (i in pool.lastIndex downTo 1) {

                val j = Random.nextInt(i + 1)

                val tmp = pool[i]

                pool[i] = pool[j]

                pool[j] = tmp
            }

            var idx = 0

            val simBoard = board.toMutableList()

            // 补齐公共牌
            while (simBoard.size < 5) {

                simBoard.add(pool[idx++])
            }

            val myBest = bestOfFive(hero + simBoard)

            var tiedPlayers = 1

            var beaten = false

            // 模拟其他玩家
            for (p in 1 until players) {

                val opponent = listOf(
                    pool[idx++],
                    pool[idx++]
                )

                val opponentBest = bestOfFive(
                    opponent + simBoard
                )

                when {

                    opponentBest > myBest -> {
                        beaten = true
                        break
                    }

                    opponentBest == myBest -> {
                        tiedPlayers++
                    }
                }
            }

            // 平局按底池份额计算
            if (!beaten) {
                totalEquity += 1.0 / tiedPlayers
            }
        }

        val equity = totalEquity / trials

        val potOdds = if (toCall <= 0.0) {

            0.0

        } else {

            toCall / (pot + toCall)
        }

        val action = when {

            toCall <= 0.0 -> {
                "可以过牌或考虑试探下注"
            }

            equity >= potOdds -> {
                "正期望，建议考虑跟注或加注"
            }

            else -> {
                "负期望，建议考虑弃牌"
            }
        }

        val eqPct = String.format(
            java.util.Locale.US,
            "%.1f",
            equity * 100
        )

        val poPct = String.format(
            java.util.Locale.US,
            "%.1f",
            potOdds * 100
        )

        val full =
            "模拟胜率约${eqPct}%，底池赔率${poPct}%，$action。"

        val short =
            "胜率${eqPct}%，$action"

        return full to short
    }

    // ==============================
    // 最佳五张牌
    // ==============================

    private fun bestOfFive(cards: List<Int>): Long {

        if (cards.size < 5) return -1L

        var best = -1L

        val n = cards.size

        // 枚举所有五张牌组合
        for (a in 0 until n - 4) {

            for (b in a + 1 until n - 3) {

                for (c in b + 1 until n - 2) {

                    for (d in c + 1 until n - 1) {

                        for (e in d + 1 until n) {

                            val five = listOf(
                                cards[a],
                                cards[b],
                                cards[c],
                                cards[d],
                                cards[e]
                            )

                            val score = score5(five)

                            if (score > best) {
                                best = score
                            }
                        }
                    }
                }
            }
        }

        return best
    }

    // ==============================
    // 五张牌牌型评分
    // ==============================

    private fun score5(cards: List<Int>): Long {

        if (cards.size != 5) return -1L

        val values = cards.map {
            it / 4 + 2
        }.sortedDescending()

        val cardSuits = cards.map {
            it % 4
        }

        val flush = cardSuits.all {
            it == cardSuits[0]
        }

        val counts = values.groupingBy {
            it
        }.eachCount()

        val groups = counts.entries.sortedWith(
            compareByDescending<Map.Entry<Int, Int>> {
                it.value
            }.thenByDescending {
                it.key
            }
        )

        val unique = values.distinct()

        val straightHigh = when {

            unique.size != 5 -> 0

            unique.first() - unique.last() == 4 -> {
                unique.first()
            }

            unique == listOf(14, 5, 4, 3, 2) -> {
                5
            }

            else -> 0
        }

        val straight = straightHigh > 0

        val category: Int

        val kickers: List<Int>

        when {

            // 同花顺
            straight && flush -> {
                category = 8
                kickers = listOf(straightHigh)
            }

            // 四条
            groups[0].value == 4 -> {
                category = 7

                kickers = listOf(
                    groups[0].key,
                    groups[1].key
                )
            }

            // 葫芦
            groups[0].value == 3 &&
                groups.getOrNull(1)?.value == 2 -> {

                category = 6

                kickers = listOf(
                    groups[0].key,
                    groups[1].key
                )
            }

            // 同花
            flush -> {
                category = 5
                kickers = values
            }

            // 顺子
            straight -> {
                category = 4
                kickers = listOf(straightHigh)
            }

            // 三条
            groups[0].value == 3 -> {

                category = 3

                kickers = listOf(
                    groups[0].key
                ) + groups.drop(1).map {
                    it.key
                }
            }

            // 两对
            groups[0].value == 2 &&
                groups.getOrNull(1)?.value == 2 -> {

                category = 2

                kickers = listOf(
                    groups[0].key,
                    groups[1].key,
                    groups[2].key
                )
            }

            // 一对
            groups[0].value == 2 -> {

                category = 1

                kickers = listOf(
                    groups[0].key
                ) + groups.drop(1).map {
                    it.key
                }
            }

            // 高牌
            else -> {
                category = 0
                kickers = values
            }
        }

        // 固定五位编码，保证牌型比较正确
        var score = category.toLong()

        for (i in 0 until 5) {

            val value = kickers.getOrNull(i) ?: 0

            score = score * 15L + value
        }

        return score
    }
}
