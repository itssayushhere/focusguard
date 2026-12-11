package com.focusguard

object Quotes {
    val ALL = listOf(
        "We are what we repeatedly do. Excellence, then, is not an act, but a habit. — Will Durant",
        "The successful warrior is the average man, with laser-like focus. — Bruce Lee",
        "You will never reach your destination if you stop and throw stones at every dog that barks. — Winston Churchill",
        "Discipline is choosing between what you want now and what you want most. — Abraham Lincoln (attributed)",
        "It is not that we have a short time to live, but that we waste a lot of it. — Seneca",
        "The future depends on what you do today. — Mahatma Gandhi",
        "Starve your distractions, feed your focus.",
        "Concentrate all your thoughts upon the work at hand. The sun's rays do not burn until brought to a focus. — Alexander Graham Bell",
        "You have power over your mind — not outside events. Realize this, and you will find strength. — Marcus Aurelius",
        "Lost time is never found again. — Benjamin Franklin",
        "The man who moves a mountain begins by carrying away small stones. — Confucius",
        "Small daily improvements over time lead to stunning results. — Robin Sharma",
        "Your future self is watching you right now through memories.",
        "Don't trade what you want most for what you want right now.",
        "Every time you say no to a cheap dopamine hit, you get a little stronger.",
    )

    fun random(): String = ALL.random()
}
