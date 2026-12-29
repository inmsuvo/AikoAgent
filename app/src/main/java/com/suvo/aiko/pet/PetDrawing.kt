package com.suvo.aiko.pet

/** Every pet. [id] is what Settings saves; [emoji] follows its name in "I'm …!", [treatEmoji] is on the menu's Treat chip. */
enum class PetKind(val id: String, val emoji: String, val treatEmoji: String, val specialEmoji: String) {
    GEMMY("gemmy", "💜", "⭐", "✨"),
    KITSU("kitsu", "🦊", "🍣", "🔥"),
    FROST("frost", "🐻‍❄️", "🐟", "🪓"),
    BEEP("beep", "🤖", "🔋", "📡"),
    MOCHI("mochi", "🐱", "🥛", "😽"),
    CINDER("cinder", "🐉", "🌶️", "🔥"),
    MIST("mist", "👻", "🍬", "🌫️"),
    LOTL("lotl", "🦎", "🦐", "🫧"),
    /** A picture pet from a pet pack (its saved pack ID); its name, treat and move come from the pack. */
    PACK("pack", "🐾", "🍪", "✨");

    val displayName: String get() = when (this) {
        GEMMY -> "Gemmy"
        KITSU -> "Kitsu"
        FROST -> "Frost"
        BEEP -> "Beep"
        MOCHI -> "Mochi"
        CINDER -> "Cinder"
        MIST -> "Mist"
        LOTL -> "Lotl"
        PACK -> "Custom Pack"
    }

    /** A few words under the name in the pet grid. */
    val tag: String get() = when (this) {
        GEMMY -> "Sparkly buddy"
        KITSU -> "Spirit fox"
        FROST -> "Cozy polar bear"
        BEEP -> "Pocket bot"
        MOCHI -> "Sleepy cat"
        CINDER -> "Tiny dragon"
        MIST -> "Shy ghost"
        LOTL -> "Happy axolotl"
        PACK -> "Custom sprites"
    }

    /** What it is and does (the pet's own settings page). */
    val about: String get() = when (this) {
        GEMMY -> "Floats nearby, cheers you on, and sparkles when tasks finish."
        KITSU -> "Swishes its tails and conjures foxfire wisps."
        FROST -> "A chill polar bear who loves fish treats and snowy hops."
        BEEP -> "Beeps, scans the screen, and pings when your agent finishes."
        MOCHI -> "Purrs softly, naps often, and chases treats across the screen."
        CINDER -> "Puffs little flames and guards your workspace."
        MIST -> "Phases in and out of sight with playful spooky energy."
        LOTL -> "Blows shimmering bubbles and wiggles its gills."
        PACK -> "A custom image-based pet pack."
    }

    /** The color sets (palette index = position); each pet's art has the same count. */
    val lookNames: List<String> get() = when (this) {
        GEMMY -> listOf("Classic", "Mint", "Sunset", "Midnight")
        KITSU -> listOf("Amber", "Snow", "Spirit", "Shadow")
        FROST -> listOf("Polar", "Arctic", "Honey", "Cocoa")
        BEEP -> listOf("Silver", "Retro", "Rose", "Gold")
        MOCHI -> listOf("Snow", "Ginger", "Tuxedo", "Tabby")
        CINDER -> listOf("Ember", "Jade", "Sapphire", "Amethyst")
        MIST -> listOf("Classic", "Mint", "Lilac", "Pumpkin")
        LOTL -> listOf("Pink", "Wild", "Gold", "Blue")
        PACK -> emptyList()
    }

    /** The pet's one extra choice (tail count, axe, bell), or null. */
    val optionLabel: String? get() = when (this) {
        KITSU -> "Tails"
        FROST -> "Mini Axe"
        MOCHI -> "Collar Bell"
        else -> null
    }

    val optionValues: List<String> get() = when (this) {
        KITSU -> listOf("1", "3", "5", "7", "9")
        FROST, MOCHI -> listOf("On", "Off")
        else -> emptyList()
    }

    val defaultOption: Int get() = when (this) {
        KITSU -> 4 // nine tails
        else -> 0
    }

    /** The signature move's name on the long-press menu and in Settings. */
    fun specialLabel(look: PetLook): String = when (this) {
        GEMMY -> "Sparkle Burst"
        KITSU -> "Foxfire"
        FROST -> if (look.option(this) == 0) "Timber Chop" else "Snow Hop"
        BEEP -> "Radar Ping"
        MOCHI -> "Big Purr"
        CINDER -> "Flame Puff"
        MIST -> "Ghost Phase"
        LOTL -> "Bubble Pop"
        PACK -> "Special"
    }

    companion object {
        fun of(id: String?): PetKind = entries.firstOrNull { it.id == id } ?: GEMMY
        /** The code-drawn pets (the gallery's first part). */
        val drawn: List<PetKind> get() = entries.filter { it != PACK }
    }
}

/** One pet's look: color set, its extra option (-1 = the pet's default) and a nickname ("" = its own name). */
data class PetLook(val palette: Int = 0, val option: Int = -1, val nickname: String = "") {
    fun option(kind: PetKind): Int = if (option in kind.optionValues.indices) option else kind.defaultOption
    fun name(kind: PetKind): String = nickname.trim().ifEmpty { kind.displayName }
}

/** Ready-made battery / smoothness settings: still after [restAfter] s (0 = never), hover and moving frame rates. */
enum class PetPower(val restAfter: Int, val idleFps: Int, val moveFps: Int) {
    SAVER(2, 20, 30),
    BALANCED(5, 30, 0),
    LIVELY(15, 30, 0),
    ALWAYS(0, 30, 0)
}

/** Builds the art for [kind] in [look] at [d] px per dp (already times the user's size). */
fun createPetArt(kind: PetKind, look: PetLook, d: Float): PetArt {
    val p = look.palette.coerceIn(0, 3)
    val o = look.option(kind)
    return when (kind) {
        PetKind.GEMMY -> GemmyArt(d, p)
        PetKind.KITSU -> KitsuArt(d, p, tails = intArrayOf(1, 3, 5, 7, 9)[o.coerceIn(0, 4)])
        PetKind.FROST -> FrostArt(d, p, axe = o == 0)
        PetKind.BEEP -> BeepArt(d, p)
        PetKind.MOCHI -> MochiArt(d, p, bell = o == 0)
        PetKind.CINDER -> CinderArt(d, p)
        PetKind.MIST -> MistArt(d, p)
        PetKind.LOTL -> LotlArt(d, p)
        PetKind.PACK -> GemmyArt(d, p)
    }
}

/** What a pet says. Shared lines for everyone, plus each pet's own hello, taps, signature move and treat. */
class PetLines(
    private val kind: PetKind,
    private val petName: String,
    private val axe: Boolean = true,
    private val custom: Map<String, List<String>> = emptyMap(),
    private val emoji: String = kind.emoji,
    private val special: String = ""
) {
    private fun c(key: String): String? = custom[key]?.randomOrNull()?.replace("{name}", petName)

    fun name(): String = c("name") ?: "I'm $petName! $emoji"

    fun hello(): String = c("hello") ?: when (kind) {
        PetKind.GEMMY -> listOf("Hi! 👋", "Hey there!", "Hello friend!").random()
        PetKind.KITSU -> listOf("Hi! 👋", "Kon-kon! 🦊").random()
        PetKind.FROST -> listOf("Hi! 👋", "Stay frosty! ❄️").random()
        PetKind.BEEP -> listOf("Hi! 👋", "Beep boop! Systems ready.").random()
        PetKind.MOCHI -> listOf("Hi! 👋", "Mrrrow~ 🐱").random()
        PetKind.CINDER -> listOf("Hi! 👋", "Ready to fire it up! 🔥").random()
        PetKind.MIST -> listOf("Hi! 👋", "Boo! Just kidding~ 👻").random()
        PetKind.LOTL -> listOf("Hi! 👋", "Blub blub! 🫧").random()
        PetKind.PACK -> listOf("Hi! 👋", "Hey there!", "Hello friend!").random()
    }

    fun tap(): String = c("tap") ?: (
        when (kind) {
            PetKind.GEMMY -> listOf(
                "Hehe, that tickles!", "Need a hand?", "Let's build something cool!",
                "Bugs? Where?!", "You're doing great!", "Coffee break?"
            )
            PetKind.KITSU -> listOf("Fluffy tails!", "Foxfire ready!", "Need a trick?", "Watching closely~", "Swish swish!")
            PetKind.FROST -> listOf("Brrr, cozy!", "Got any fish?", "Chill vibes only.", "Ready to roll!", "Snow day?")
            PetKind.BEEP -> listOf("Beep!", "Battery 100%!", "Compiling fun...", "Ping!", "All circuits green.")
            PetKind.MOCHI -> listOf("Purrr...", "Head pats please!", "Is it nap time?", "Mew!", "Soft paws~")
            PetKind.CINDER -> listOf("Rawr! 🔥", "Toasty!", "Spicy snacks?", "Guarding the code!", "Little flame!")
            PetKind.MIST -> listOf("Oooooh~", "Floating by!", "Can you see me?", "Spooky cute!", "Boo!")
            PetKind.LOTL -> listOf("Wiggle wiggle!", "Bubble time!", "Happy gills!", "Blub!", "Swim swim~")
            PetKind.PACK -> listOf("Hehe, that tickles!", "Need a hand?", "You're doing great!")
        } + name()
        ).random()

    fun special(): String = c("special") ?: when (kind) {
        PetKind.GEMMY -> "Sparkle burst! ✨"
        PetKind.KITSU -> "Foxfire dance! 🔥"
        PetKind.FROST -> if (axe) "Timber! 🪓" else "Snow hop! ❄️"
        PetKind.BEEP -> "Scanning area... 📡"
        PetKind.MOCHI -> "Maximum purr~ 😽"
        PetKind.CINDER -> "Mini fireball! 🔥"
        PetKind.MIST -> "Fading out... 🌫️"
        PetKind.LOTL -> "Blowing a giant bubble! 🫧"
        PetKind.PACK -> special.ifEmpty { "✨" }
    }

    /** The second half of a two-part move (the ghost coming back, the bubble popping). */
    fun special2(): String = when (kind) {
        PetKind.MIST -> "Peekaboo! 👻"
        PetKind.LOTL -> "Pop! 🫧"
        else -> special()
    }

    fun eat(): String = c("eat") ?: listOf(
        "Yum! 😋",
        when (kind) {
            PetKind.GEMMY -> "Star crunch! ⭐"
            PetKind.KITSU -> "Sushi time! 🍣"
            PetKind.FROST -> "Fresh fish! 🐟"
            PetKind.BEEP -> "Recharged! 🔋"
            PetKind.MOCHI -> "Warm milk~ 🥛"
            PetKind.CINDER -> "Extra spicy! 🌶️"
            PetKind.MIST -> "Sweet candy! 🍬"
            PetKind.LOTL -> "Tasty shrimp! 🦐"
            PetKind.PACK -> "Yum! 😋"
        }
    ).random()

    fun work(): String = c("work") ?: listOf(
        "On it!", "Thinking… 🤔", "Agent is cooking...",
        when (kind) {
            PetKind.GEMMY -> "On it!"
            PetKind.KITSU -> "Weaving a spell..."
            PetKind.FROST -> "Chopping through it..."
            PetKind.BEEP -> "Processing..."
            PetKind.MOCHI -> "Paw-sing to think..."
            PetKind.CINDER -> "Heating up..."
            PetKind.MIST -> "Haunting the logs..."
            PetKind.LOTL -> "Bubbling ideas..."
            PetKind.PACK -> "On it!"
        }
    ).random()

    fun grab(): String = c("grab") ?: listOf("Woah! 😲", "Where are we going?", "Up we go!", "Careful with me!").random()
    fun fling(): String = c("fling") ?: listOf("Wheeee! 🚀", "Yaaay! 🎢", "Woohoo!").random()
    fun ouch(): String = c("ouch") ?: listOf("Ouch! 💫", "Oof!", "Bonk! 🤕").random()
    fun dizzy(): String = c("dizzy") ?: listOf("Woah, dizzy!", "The room is spinning...").random()
    fun angry(): String = c("angry") ?: listOf("Hey, stop poking!", "Grr, that's enough!").random()
    fun wake(): String = c("wake") ?: listOf("Huh? I'm awake!", "Five more minutes...", "Wha— oh, hi!").random()
    fun done(): String = c("done") ?: listOf("Done! ✨", "Ta-da!", "All finished!").random()
    fun dance(): String = c("dance") ?: "Let's dance! 💃"
    fun nap(): String = c("nap") ?: "Nap time... 💤"
    fun bye(): String = c("bye") ?: "Bye bye! 👋"
    fun waiting(chatTitle: String, appLine: String): String = c("waiting")?.replace("{chat}", chatTitle) ?: appLine
    fun failed(line: String): String = c("error") ?: line

    companion object {
        val EMPTY get() = PetLines(PetKind.GEMMY, "Gemmy")
    }
}
