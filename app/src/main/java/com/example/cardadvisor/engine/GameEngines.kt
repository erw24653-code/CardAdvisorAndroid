package com.example.cardadvisor.engine

import kotlin.random.Random

enum class GameMode(val label: String) {
    CN_MAHJONG("国标麻将"),
    JP_MAHJONG("日本立直麻将"),
    DOUDIZHU("斗地主"),
    HOLDEM("德州扑克")
}

object GameEngines {
    val tileNames = listOf(
        "1万","2万","3万","4万","5万","6万","7万","8万","9万",
        "1条","2条","3条","4条","5条","6条","7条","8条","9条",
        "1筒","2筒","3筒","4筒","5筒","6筒","7筒","8筒","9筒",
        "东","南","西","北","中","发","白"
    )

    val ddzRanks = listOf("大王","小王","2","A","K","Q","J","10","9","8","7","6","5","4","3")
    val ddzInit = mapOf(
        "大王" to 1, "小王" to 1, "2" to 4, "A" to 4, "K" to 4, "Q" to 4, "J" to 4,
        "10" to 4, "9" to 4, "8" to 4, "7" to 4, "6" to 4, "5" to 4, "4" to 4, "3" to 4
    )

    fun analyzeMahjong(
        mode: GameMode,
        hand: IntArray,
        river: IntArray,
        hasRiichi: Boolean
    ): Pair<String, String> {
        val indices = (0 until 34).filter { hand[it] > 0 }
        if (indices.isEmpty()) return "请先录入至少 1 张手牌。" to "请先录入手牌"

        val suitCounts = intArrayOf(
            (0 until 9).sumOf { hand[it] },
            (9 until 18).sumOf { hand[it] },
            (18 until 27).sumOf { hand[it] }
        )
        val mainSuit = suitCounts.indices.maxByOrNull { suitCounts[it] } ?: 0

        val bestIdx = indices.maxByOrNull { i ->
            val rem = (4 - hand[i] - river[i]).coerceAtLeast(0)
            val isHonor = i >= 27
            if (mode == GameMode.JP_MAHJONG && hasRiichi) {
                val genbutsu = if (river[i] > 0) 60 else 0
                val deadBonus = if (rem == 0) 45 else 0
                val midDanger = if (!isHonor && (i % 9) in listOf(3, 4, 5) && river[i] == 0) -35 else 0
                genbutsu + deadBonus + midDanger - hand[i] * 20
            } else {
                val suit = i / 9
                val neighbor = if (!isHonor && ((i % 9 > 0 && hand[i - 1] > 0) || (i % 9 < 8 && hand[i + 1] > 0))) 1 else 0
                (if (isHonor) 18 else 0) +
                    (if (!isHonor && suit != mainSuit) 14 else 0) -
                    neighbor * 18 - (hand[i] - 1) * 28 +
                    (if (rem == 1 && mode == GameMode.CN_MAHJONG) 6 else 0)
            }
        } ?: indices.first()

        val name = tileNames[bestIdx]
        val rem = (4 - hand[bestIdx] - river[bestIdx]).coerceAtLeast(0)
        return when {
            mode == GameMode.JP_MAHJONG && hasRiichi -> {
                val safe = if (river[bestIdx] > 0) "现物兜牌" else "低危弃牌"
                "警告，他家已立直。建议切$name，$safe，场外剩${rem}张。" to "打$name"
            }
            mode == GameMode.CN_MAHJONG -> {
                val suitName = listOf("万", "条", "筒")[mainSuit]
                "国标建议打${name}。主攻${suitName}子番型，场外剩${rem}张。" to "打$name"
            }
            else -> "建议打${name}，保留搭子，场外剩${rem}张。" to "打$name"
        }
    }

    fun analyzeDoudizhu(played: Map<String, Int>): Pair<String, String> {
        val remMap = ddzInit.mapValues { (k, v) -> (v - (played[k] ?: 0)).coerceAtLeast(0) }
        val kingRem = (remMap["大王"] ?: 0) + (remMap["小王"] ?: 0)
        val twoRem = remMap["2"] ?: 0
        val bombAlerts = remMap.filter { (k, v) -> k !in listOf("大王", "小王") && v == 4 }.keys.take(2)
        val warn = if (bombAlerts.isNotEmpty()) "注意，${bombAlerts.joinToString("、")}可能成炸弹。" else "暂无满四张炸弹预警。"
        val full = "王剩${kingRem}张，2剩${twoRem}张。$warn"
        return full to "王剩$kingRem，2剩$twoRem"
    }

    fun analyzeHoldem(heroStr: String, boardStr: String, players: Int, pot: Double, toCall: Double): Pair<String, String> {
        val ranks = "23456789TJQKA"
        val suits = "shdc"
        fun parse(s: String): List<Int> = s.trim().split(Regex("[\\s,]+")).mapNotNull { tok ->
            if (tok.length < 2) return@mapNotNull null
            val r = ranks.indexOf(tok[0].uppercaseChar())
            val u = suits.indexOf(tok[1].lowercaseChar())
            if (r >= 0 && u >= 0) r * 4 + u else null
        }
        val hero = parse(heroStr)
        val board = parse(boardStr)
        if (hero.size != 2) return "请输入 2 张合法底牌，例如 As Kh。" to "请输入底牌"

        val used = (hero + board).toSet()
        val deck = (0 until 52).filter { it !in used }
        val trials = 900
        var wins = 0

        repeat(trials) {
            val pool = deck.toMutableList()
            for (i in pool.lastIndex downTo 1) {
                val j = Random.nextInt(i + 1)
                val tmp = pool[i]; pool[i] = pool[j]; pool[j] = tmp
            }
            var idx = 0
            val simBoard = board.toMutableList()
            while (simBoard.size < 5) simBoard.add(pool[idx++])
            val myBest = bestOfFive(hero + simBoard)
            var beatAll = true
            for (p in 1 until players.coerceIn(2, 9)) {
                val opp = listOf(pool[idx++], pool[idx++])
                if (bestOfFive(opp + simBoard) > myBest) {
                    beatAll = false
                    break
                }
            }
            if (beatAll) wins++
        }

        val equity = wins.toDouble() / trials
        val potOdds = if (toCall <= 0.0) 0.0 else toCall / (pot + toCall)
        val action = if (toCall <= 0.0) "过牌或试探下注" else if (equity >= potOdds) "正期望，建议跟注或加注" else "负期望，建议弃牌"
        val eqPct = String.format("%.1f", equity * 100)
        val poPct = String.format("%.1f", potOdds * 100)
        return "胜率约${eqPct}%，底池赔率${poPct}%，$action。" to "胜率${eqPct}%，$action"
    }

    private fun bestOfFive(cards: List<Int>): Long {
        var best = -1L
        val n = cards.size
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val sub = ArrayList<Int>(5)
                for (k in 0 until n) if (k != i && k != j) sub.add(cards[k])
                val sc = score5(sub)
                if (sc > best) best = sc
            }
        }
        return best
    }

    private fun score5(cards: List<Int>): Long {
        val vals = cards.map { it / 4 }.sortedDescending()
        val suits = cards.map { it % 4 }
        val flush = suits.all { it == suits[0] }
        val counts = vals.groupingBy { it }.eachCount()
        val groups = counts.entries.sortedWith(compareByDescending> { it.value }.thenByDescending { it.key })
        val uniq = vals.distinct()
        val straight = (uniq.size == 5 && uniq.first() - uniq.last() == 4) || uniq == listOf(12, 3, 2, 1, 0)
        val cat = when {
            straight && flush -> 8L
            groups.first().value == 4 -> 7L
            groups.first().value == 3 && groups.getOrNull(1)?.value == 2 -> 6L
            flush -> 5L
            straight -> 4L
            groups.first().value == 3 -> 3L
            groups.first().value == 2 && groups.getOrNull(1)?.value == 2 -> 2L
            groups.first().value == 2 -> 1L
            else -> 0L
        }
        var tie = 0L
        for (g in groups) tie = tie * 100L + (g.key * 20L + g.value)
        return cat * 1_000_000_000L + tie
    }
}
