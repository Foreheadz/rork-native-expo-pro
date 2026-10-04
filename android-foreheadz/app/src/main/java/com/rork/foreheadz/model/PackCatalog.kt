package com.rork.foreheadz.model

import java.text.Normalizer
import java.util.Locale

/** A purchasable celebrity pack. */
data class Pack(
    val id: String,
    val title: String,
    val emoji: String,
    val tagline: String,
    val names: Set<String>,
)

/**
 * The purchasable celebrity packs. Membership is matched by normalized name so bundled
 * and admin copies of the same celebrity resolve to one pack.
 */
object PackCatalog {
    val packs: List<Pack> = listOf(
        Pack("pack_music", "Music Icons", "🎤", "Chart-toppers & legends", setOf(
            "50 Cent", "Adele", "Ariana Grande", "Avril Lavigne", "Benson Boone", "Beyoncé",
            "Billie Eilish", "Blue Ivy Carter", "Bruno Mars", "Cardi B", "Carrie Underwood",
            "Charlie Puth", "Celine Dion", "Doja Cat", "Drake", "Dua Lipa", "Ed Sheeran",
            "Gwen Stefani", "Harry Styles", "Hayley Williams", "Ice Cube", "Jay-Z",
            "Jennifer Lopez", "John Legend", "Jon Bon Jovi", "Justin Bieber", "Kendrick Lamar",
            "Kesha", "Lenny Kravitz", "Lil Wayne", "Luke Combs", "Megan Thee Stallion",
            "Mick Jagger", "Miley Cyrus", "Morgan Wallen", "Nicki Minaj", "Olivia Rodrigo",
            "Ozzy Osbourne", "Paul McCartney", "Pink", "Post Malone", "Reba McEntire",
            "Rihanna", "Sabrina Carpenter", "Sam Smith", "Snoop Dogg", "Sting", "Taylor Swift",
            "The Kid LAROI", "The Weeknd",
        )),
        Pack("pack_sports", "Sports Legends", "🏆", "GOATs of every game", setOf(
            "Aaron Rodgers", "Alex Morgan", "Angel Reese", "Anthony Edwards", "Breanna Stewart",
            "Bronny James", "Carlos Alcaraz", "Charles Leclerc", "Coco Gauff", "Conor McGregor",
            "Cooper Flagg", "Cristiano Ronaldo Jr.", "David Beckham", "David Ortiz", "Eli Manning",
            "Endrick", "Giannis Antetokounmpo", "Ja Morant", "Joel Embiid", "Jon Jones",
            "Josh Allen", "Jude Bellingham", "Khabib Nurmagomedov", "Kobe Bryant", "Lamine Yamal",
            "Lamar Jackson", "Lando Norris", "LeBron James", "Lewis Hamilton", "Luka Dončić",
            "Max Verstappen", "Megan Rapinoe", "Michael Jordan", "Mike Tyson", "Neymar Jr.",
            "Nikola Jokić", "Novak Djokovic", "Peyton Manning", "Phil Mickelson", "Rafael Nadal",
            "Ronald Acuña Jr.", "Ronda Rousey", "Rory McIlroy", "Scottie Scheffler", "Simone Biles",
            "Stephen Curry", "Tiger Woods", "Usain Bolt", "Victor Wembanyama",
        )),
        Pack("pack_toons", "Toon Universe", "🎨", "Cartoons & anime faces", setOf(
            "Aang", "Alex the Lion", "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck",
            "Dexter", "Elmo", "Eric Cartman", "Eren Yeager", "Garfield", "Goku", "Gru",
            "Jimmy Neutron", "Johnny Bravo", "Kakashi Hatake", "Kermit the Frog", "Kim possible",
            "Kung Fu Panda Master Shifu", "Mater", "Minion", "Monkey D. Luffy", "Mr. Krabs",
            "Naruto Uzumaki", "Perry the Platypus", "Pikachu", "Po", "Sasuke Uchiha", "Scrooge McDuck",
            "Shrek", "SpongeBob SquarePants", "Stitch", "Tanjiro Kamado", "Timmy Turner", "Totoro",
            "Vegeta", "Woody", "squidward",
        )),
        Pack("pack_creators", "Reality & Web", "📺", "Creators & TV faces", setOf(
            "A for Adley", "Addison Rae", "Anderson Cooper", "Bear Grylls", "Charli D'Amelio",
            "Chip Gaines", "Elon Musk", "Gordon Ramsay", "Guy Fieri", "Howie Mandel",
            "Jacob Sartorius", "JoJo Siwa", "Jules LeBlanc", "Khaby Lame", "Kylie Cantrall",
            "Mackenzie Ziegler", "Mark Cuban", "Martha Stewart", "Mike Rowe", "MrBeast",
            "Nidal Wonder", "Oprah Winfrey", "Pat Sajak", "PewDiePie", "Pokimane", "Simon Cowell",
            "Skai Jackson", "Tucker Carlson", "Valkyrae", "Vanna White",
        )),
    )

    private val combiningMarks = Regex("\\p{Mn}+")

    private val lookup: Map<String, String> by lazy {
        buildMap { packs.forEach { pack -> pack.names.forEach { put(normalized(it), pack.id) } } }
    }

    /** Case-, diacritic- and width-tolerant name key ("* Scrooge McDuck" == "scrooge mcduck"). */
    fun normalized(name: String): String {
        val trimmed = name.trim().trimStart('*').trim()
        val folded = Normalizer.normalize(trimmed, Normalizer.Form.NFKD).replace(combiningMarks, "")
        return folded.lowercase(Locale.ROOT)
    }

    /** The pack a celebrity belongs to, or null when it is free content. */
    fun packContaining(name: String): Pack? {
        val id = lookup[normalized(name)] ?: return null
        return packs.firstOrNull { it.id == id }
    }

    fun packWithId(id: String): Pack? = packs.firstOrNull { it.id == id }
}
