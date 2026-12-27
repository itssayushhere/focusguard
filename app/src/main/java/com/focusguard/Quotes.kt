package com.focusguard

/** Shown on the block screens until the user adds their own lines. Named quotes are from public-domain works. */
object Quotes {
    val ALL = listOf(
        "It is not that we have a short time to live, but that we waste a lot of it. — Seneca",
        "While we are postponing, life speeds by. — Seneca",
        "To be everywhere is to be nowhere. — Seneca",
        "Such as are thy habitual thoughts, such also will be the character of thy mind. — Marcus Aurelius",
        "No longer talk about the kind of man that a good man ought to be, but be such. — Marcus Aurelius",
        "Look within. Within is the fountain of good, and it will ever bubble up, if thou wilt ever dig. — Marcus Aurelius",
        "First say to yourself what you would be; and then do what you have to do. — Epictetus",
        "No great thing is created suddenly. — Epictetus",
        "He who conquers others is strong; he who conquers himself is mighty. — Lao Tzu",
        "A journey of a thousand miles begins with a single step. — Lao Tzu",
        "Greater than one who conquers a thousand thousand men in battle is one who conquers himself. — Dhammapada",
        "We are what we repeatedly do. Excellence, then, is not an act, but a habit. — Will Durant",
        "Dost thou love life? Then do not squander time, for that is the stuff life is made of. — Benjamin Franklin",
        "Lost time is never found again. — Benjamin Franklin",
        "He that can have patience can have what he will. — Benjamin Franklin",
        "The art of being wise is the art of knowing what to overlook. — William James",
        "All of humanity's problems stem from man's inability to sit quietly in a room alone. — Blaise Pascal",

        "You opened this for a reason. Was this it?",
        "The feed has no end. Your night does.",
        "An urge peaks and passes. Give this one ten minutes.",
        "Nobody remembers the video they scrolled past. You will remember what you built instead.",
        "Put the phone down. Drink some water. Walk to a window.",
        "Boredom is not an emergency.",
        "One clean hour beats another wasted one.",
        "You don't need more motivation. You need to close this.",
        "Sleep is worth more than the next video.",
        "Call someone you care about instead.",
        "Do the next small thing on your list.",
        "A slip is not a fall. Close it and carry on.",
        "What would you tell a friend who was doing this right now?",
        "Your attention is the one thing you can't buy back.",
        "Starve your distractions, feed your focus.",
        "Don't trade what you want most for what you want right now.",
        "Every time you say no to a cheap dopamine hit, you get a little stronger.",
        "Your future self will remember what you choose right now.",
        "This will feel the same after one more. Stop here.",
        "You set this up on a clear-headed day. Trust that person.",
    )

    fun random(): String = ALL.random()
}
