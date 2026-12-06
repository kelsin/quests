package io.github.kelsin.quests.app

import io.github.kelsin.quests.core.Interval

interface PlayLog {
    fun intervals(): List<Interval>
}

object EmptyPlayLog : PlayLog {
    override fun intervals(): List<Interval> = emptyList()
}
