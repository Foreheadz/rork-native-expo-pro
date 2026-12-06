package com.rork.foreheadz.services

import com.rork.foreheadz.model.Celebrity

/**
 * Groups faces for wrong-answer picking so men get men, women get women, and cartoon
 * characters get cartoon characters of the same sex. The feed only tags cartoons as
 * "animated", so female characters come from a known-names list (keep in sync with iOS).
 */
object AnswerGender {
    private val femaleCharacters: Set<String> = setOf(
        "kim possible", "sailor moon", "usagi tsukino", "dora the explorer", "dora", "tina belcher",
        "linda belcher", "louise belcher", "vanellope von schweetz", "vanellope", "peppa pig", "hello kitty",
        "marge simpson", "lisa simpson", "maggie simpson", "lola bunny", "minnie mouse", "daisy duck",
        "elsa", "anna", "moana", "ariel", "mulan", "rapunzel", "merida", "cinderella", "belle", "jasmine",
        "tiana", "pocahontas", "snow white", "aurora", "raya", "mirabel", "judy hopps", "velma",
        "velma dinkley", "daphne", "daphne blake", "wonder woman", "princess peach", "princess zelda",
        "bluey", "bingo", "sandy cheeks", "pearl krabs", "karen plankton", "misty", "jessie", "bo peep",
        "nami", "nico robin", "sakura haruno", "hinata hyuga", "mikasa ackerman", "nezuko kamado", "bulma",
        "chi-chi", "katara", "toph", "azula", "korra", "lucy van pelt", "wilma flintstone", "betty rubble",
        "betty boop", "jessica rabbit", "princess bubblegum", "marceline", "blossom", "bubbles", "buttercup",
        "edna mode", "dory", "elastigirl", "violet parr", "boo", "agnes", "edith", "margo", "skye",
        "everest", "daria", "meg griffin", "lois griffin", "ms. frizzle", "doc mcstuffins",
        "sofia the first", "strawberry shortcake", "rainbow dash", "twilight sparkle", "pinkie pie",
        "fluttershy", "rarity", "applejack", "kiki", "chihiro", "ponyo", "san", "nausicaa", "she-ra",
        "starfire", "raven", "gwen stacy", "spider-gwen", "harley quinn", "catwoman", "riley", "joy",
        "sadness", "disgust", "anxiety", "mabel pines", "wendy corduroy", "star butterfly", "luz noceda",
        "amphibia anne", "anne boonchuy", "cheetara", "smurfette", "olive oyl", "minnie", "lightning",
        "chun-li", "samus aran", "lara croft",
    )

    /** "male", "female", "animated-male" or "animated-female"; null when the face has no gender. */
    fun group(celebrity: Celebrity): String? = when (celebrity.gender?.lowercase()) {
        "male" -> "male"
        "female" -> "female"
        "animated" -> if (key(celebrity.name) in femaleCharacters) "animated-female" else "animated-male"
        else -> null
    }

    /** "male" or "female" across humans and cartoons, used when a group runs short. */
    private fun sex(group: String?): String? = group?.let { if (it.endsWith("female")) "female" else "male" }

    /** "male" or "female" for a face, across humans and cartoons; null when the face has no gender. */
    fun sexOf(celebrity: Celebrity): String? = sex(group(celebrity))

    private fun key(name: String): String = name.trim().trimStart('*', ' ').lowercase()

    /** Wrong answers ordered: same group + category, same group, same sex, then anyone. */
    fun wrongAnswerTiers(target: Celebrity, others: List<Celebrity>): List<List<Celebrity>> {
        val group = group(target)
        val sex = sex(group)
        val sameBoth = mutableListOf<Celebrity>()
        val sameGroup = mutableListOf<Celebrity>()
        val sameSex = mutableListOf<Celebrity>()
        val rest = mutableListOf<Celebrity>()
        for (other in others) {
            val otherGroup = group(other)
            when {
                otherGroup == group && other.category == target.category -> sameBoth += other
                otherGroup == group -> sameGroup += other
                sex != null && sex(otherGroup) == sex -> sameSex += other
                else -> rest += other
            }
        }
        return listOf(sameBoth, sameGroup, sameSex, rest)
    }
}
