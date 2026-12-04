package com.owo.sentinel

// What Sentinel's OWO says. Calm, dutiful, reassuring; never scary (a stolen phone is stressful enough).
// Facts are well-established ones only: OWO must never teach anyone something false.

import kotlin.random.Random

object OwoLines {
    private fun pick(vararg s: String) = s[Random.nextInt(s.size)]

    fun armed(n: Int) = pick("your SIMs are on my list 🫡", "armed. $n card${if (n == 1) "" else "s"} on file 🫡", "noted and stamped 🫡")
    fun saved() = pick("filed ✓", "noted. I'll use it if I need to", "saved to the record ✓")
    fun test() = pick("test sent. over and out 📻", "radio check… sent ✓")
    fun lost() = pick("searching… reports go to your trusted number", "on the lookout 🔭", "alert! I'm reporting where we are")
    fun clear() = pick("all clear ✓ your SIM is back", "false alarm? all clear ✓")
    fun need() = pick("I need this to do my job 👆", "one thing first: tap the red box 👆")
    fun unarmed() = pick("tap Arm so I know your SIM cards", "no SIMs on file yet. tap Arm")
    fun fine() = pick("all quiet on my watch 👀", "SIMs checked. all in order ✓", "on duty 🫡")

    fun morning() = pick("good morning ☀ all quiet overnight", "morning! nothing to report ✓")
    fun late() = pick("night shift. I'll keep watch 🌙", "go to sleep, I've got this 🌙")

    fun tap() = pick("hi!", "papers, please 🛂", "OWO on duty!", "all in order", "o w o")
    fun wake() = pick("I was NOT asleep 👀", "huh? just resting my eyes on duty", "standing guard! totally awake")
    fun drop() = pick("wheee!", "whoa, my cap!", "officer down!", "again! again!")

    fun fact() = "did you know? " + FACTS[Random.nextInt(FACTS.size)]
    private val FACTS = listOf(
        "the first SIM cards were made in 1991, in Germany, for a Finnish network.",
        "SIM stands for Subscriber Identity Module.",
        "every phone has a unique 15-digit number called the IMEI.",
        "dialling *#06# shows your phone's IMEI.",
        "an eSIM is a SIM built into the phone itself.",
        "a nano-SIM is only about 12 × 9 mm.",
        "the swirly guilloche patterns on banknotes and passports are hard to copy.",
        "the two lines of <<< at the bottom of a passport are its machine-readable zone.",
        "a phone needs signals from at least four GPS satellites to pin down where it is.",
        "besides GPS, there are Galileo, GLONASS and BeiDou satellite systems.",
        "phones can also find themselves using nearby Wi-Fi networks and cell towers.",
        "Google's Find My Device can ring, lock or erase a lost Android phone.",
        "the first text message, \"Merry Christmas\", was sent in 1992.",
        "a single SMS holds up to 160 characters.",
        "a strong screen lock is your phone's first line of defence.",
    )
}
