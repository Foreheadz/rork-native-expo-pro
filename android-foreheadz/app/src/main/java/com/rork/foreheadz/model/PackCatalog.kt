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
        Pack("pack_music_1", "Music Icons Pack 1", "🎤", "Chart-toppers & legends", setOf(
            "Adele", "Avril Lavigne", "Benson Boone", "Billie Eilish", "Bruno Mars", "Carrie Underwood",
            "Celine Dion", "Drake", "Dua Lipa", "Harry Styles", "Ice Cube", "Jay-Z", "Jennifer Lopez",
            "Kendrick Lamar", "Miley Cyrus", "Morgan Wallen", "Nicki Minaj", "Olivia Rodrigo",
            "Ozzy Osbourne", "Paul McCartney", "Pink", "Post Malone", "Sabrina Carpenter", "Snoop Dogg",
            "Taylor Swift",
        )),
        Pack("pack_music_2", "Music Icons Pack 2", "🎸", "Anthems & headliners", setOf(
            "50 Cent", "Ariana Grande", "Beyoncé", "Blue Ivy Carter", "Cardi B", "Charlie Puth",
            "Doja Cat", "Ed Sheeran", "Gwen Stefani", "Hayley Williams", "John Legend", "Jon Bon Jovi",
            "Justin Bieber", "Kesha", "Lenny Kravitz", "Lil Wayne", "Luke Combs", "Megan Thee Stallion",
            "Mick Jagger", "Reba McEntire", "Rihanna", "Sam Smith", "Sting", "The Kid LAROI", "The Weeknd",
        )),
        Pack("pack_sports_1", "Sports Legends Pack 1", "🏆", "GOATs of every game", setOf(
            "Aaron Rodgers", "Alex Morgan", "Bronny James", "Charles Leclerc", "Coco Gauff",
            "Conor McGregor", "Endrick", "Giannis Antetokounmpo", "Jude Bellingham",
            "Khabib Nurmagomedov", "Lamar Jackson", "Lewis Hamilton", "Max Verstappen",
            "Michael Jordan", "Neymar Jr.", "Nikola Jokić", "Peyton Manning", "Phil Mickelson",
            "Rafael Nadal", "Ronda Rousey", "Simone Biles", "Stephen Curry", "Tiger Woods",
            "Usain Bolt", "Victor Wembanyama",
        )),
        Pack("pack_sports_2", "Sports Legends Pack 2", "🥇", "Champions & rising stars", setOf(
            "A'ja Wilson", "Angel Reese", "Anthony Edwards", "Breanna Stewart", "Carlos Alcaraz",
            "Cooper Flagg", "Cristiano Ronaldo Jr.", "David Beckham", "David Ortiz", "Eli Manning",
            "Ja Morant", "Joel Embiid", "Jon Jones", "Josh Allen", "Lamine Yamal", "Lando Norris",
            "LeBron James", "Luka Dončić", "Megan Rapinoe", "Mike Tyson", "Novak Djokovic",
            "Ronald Acuña Jr.", "Rory McIlroy", "Scottie Scheffler", "Kobe Bryant",
        )),
        Pack("pack_toons", "Toon Universe", "🎨", "Cartoons & anime faces", setOf(
            "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck", "Dora the Explorer",
            "Elmo", "Eric Cartman", "Garfield", "Goku", "Gru", "Kermit the Frog", "Minion",
            "Monkey D. Luffy", "Mr. Krabs", "Naruto Uzumaki", "Patrick Star", "Perry the Platypus",
            "Pikachu", "Po", "Scrooge McDuck", "Shrek", "Squidward", "SpongeBob SquarePants", "Woody",
        )),
        Pack("pack_creators", "Reality & Web", "📺", "Creators & TV faces", setOf(
            "A for Adley", "Addison Rae", "Anderson Cooper", "Bear Grylls", "Charli D'Amelio",
            "Elon Musk", "Gordon Ramsay", "Guy Fieri", "Howie Mandel", "JoJo Siwa", "Khaby Lame",
            "Mackenzie Ziegler", "Mark Cuban", "Martha Stewart", "Mike Rowe", "MrBeast",
            "Oprah Winfrey", "Pat Sajak", "PewDiePie", "Pokimane", "Simon Cowell", "Skai Jackson",
            "Tucker Carlson", "Valkyrae", "Vanna White",
        )),
        Pack("pack_movies", "Movie Icons", "🎬", "Blockbuster legends", setOf(
            "Angelina Jolie", "Anne Hathaway", "Arnold Schwarzenegger", "Brad Pitt", "Chris Evans",
            "Chris Hemsworth", "Chris Pratt", "Dwayne Johnson", "Emma Watson", "Hugh Jackman",
            "Jackie Chan", "Jennifer Lawrence", "Johnny Depp", "Julia Roberts", "Keanu Reeves",
            "Leonardo DiCaprio", "Margot Robbie", "Robert Downey Jr.", "Ryan Reynolds",
            "Scarlett Johansson", "Sylvester Stallone", "Tom Cruise", "Tom Hanks", "Will Smith",
            "Zendaya",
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
