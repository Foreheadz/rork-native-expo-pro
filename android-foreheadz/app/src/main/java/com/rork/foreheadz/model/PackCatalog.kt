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
        // Music and Sports were each two packs until 2026-12-09; pack_music_2 and pack_sports_2
        // are retired (owners grandfathered in StoreService). Less famous names moved to free play.
        Pack("pack_music_1", "Music Icons", "🎤", "Chart-toppers & legends", setOf(
            "Taylor Swift", "Beyoncé", "Rihanna", "Adele", "Billie Eilish", "Ariana Grande", "Drake",
            "Ed Sheeran", "Justin Bieber", "Bruno Mars", "Harry Styles", "The Weeknd", "Sabrina Carpenter",
            "Olivia Rodrigo", "Dua Lipa", "Miley Cyrus", "Post Malone", "Kendrick Lamar", "Jay-Z",
            "Snoop Dogg", "Nicki Minaj", "Jennifer Lopez", "Paul McCartney", "Celine Dion", "Cardi B",
        )),
        Pack("pack_sports_1", "Sports Legends", "🏆", "GOATs of every game", setOf(
            "Michael Jordan", "LeBron James", "Kobe Bryant", "Tiger Woods", "Stephen Curry", "Simone Biles",
            "Usain Bolt", "Mike Tyson", "David Beckham", "Shohei Ohtani", "Peyton Manning", "Conor McGregor",
            "Rafael Nadal", "Novak Djokovic", "Neymar Jr.", "Lewis Hamilton", "Aaron Rodgers", "Josh Allen",
            "Lamar Jackson", "Giannis Antetokounmpo", "Angel Reese", "Coco Gauff", "Eli Manning",
            "Ronda Rousey", "Luka Dončić", "Alex Morgan",
        )),
        Pack("pack_toons", "Toon Universe", "🎨", "Cartoons & anime faces", setOf(
            "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck", "Dora the Explorer",
            "Elmo", "Eric Cartman", "Garfield", "Goku", "Minion", "Ryder", "Vegeta",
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
        Pack("pack_screen_legends", "Screen Legends", "⭐", "Hollywood royalty", setOf(
            "Al Pacino", "Robert De Niro", "Jack Nicholson", "Meryl Streep", "Morgan Freeman", "Clint Eastwood", "Sean Connery", "Helen Mirren", "Jodie Foster", "Sigourney Weaver", "Diane Lane", "Sally Field", "Gary Oldman", "Christopher Walken", "Ed Harris", "Tommy Lee Jones", "Ian McKellen", "Michelle Yeoh", "Viola Davis", "Cate Blanchett", "Nicole Kidman", "Kevin Costner", "Mel Gibson", "Dennis Quaid", "Tim Robbins", "Annette Bening", "Emma Thompson", "Sam Elliott",
        )),
        Pack("pack_tv_favorites", "TV Favorites", "🛋️", "Binge-watch regulars", setOf(
            "Jennifer Aniston", "Courteney Cox", "Lisa Kudrow", "Bryan Cranston", "Jason Bateman", "Steve Carell", "Tina Fey", "Jon Hamm", "Neil Patrick Harris", "Jason Segel", "Kristen Bell", "Tom Selleck", "Bob Saget", "Claire Danes", "Sarah Paulson", "Giancarlo Esposito", "David Harbour", "Norman Reedus", "Jon Bernthal", "Quinta Brunson", "Jeremy Allen White", "Ayo Edebiri", "Aubrey Plaza", "Bill Hader", "Andy Samberg", "Jason Sudeikis", "Ken Jeong", "Kristen Wiig",
        )),
        Pack("pack_rising_stars", "Rising Stars", "🚀", "The new A-list", setOf(
            "Timothée Chalamet", "Jenna Ortega", "Sydney Sweeney", "Jacob Elordi", "Austin Butler", "Florence Pugh", "Anya Taylor-Joy", "Glen Powell", "Millie Bobby Brown", "Finn Wolfhard", "Gaten Matarazzo", "Noah Schnapp", "Joe Keery", "Bella Ramsey", "Ana de Armas", "Saoirse Ronan", "Elle Fanning", "Dakota Johnson", "Taron Egerton", "Nicholas Hoult", "Daisy Ridley", "John Boyega", "Dylan O'Brien", "Lily Collins", "Daniel Kaluuya", "Lee Jung-jae", "Dev Patel", "Shailene Woodley",
        )),
        Pack("pack_action_heroes", "Action Heroes", "💥", "Stunts, capes & car chases", setOf(
            "Harrison Ford", "Bruce Willis", "Bruce Lee", "Jason Statham", "Vin Diesel", "Jean-Claude Van Damme", "Jason Momoa", "Henry Cavill", "Gal Gadot", "Tom Hardy", "Idris Elba", "Liam Neeson", "Daniel Craig", "Pierce Brosnan", "Christian Bale", "Mark Wahlberg", "Matt Damon", "Kurt Russell", "Samuel L. Jackson", "Russell Crowe", "Charlize Theron", "Halle Berry", "Zoe Saldaña", "Orlando Bloom", "Tom Holland", "Tom Hiddleston", "Mark Ruffalo", "Sebastian Stan",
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
