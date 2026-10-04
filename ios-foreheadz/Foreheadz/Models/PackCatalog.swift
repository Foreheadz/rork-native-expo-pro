import Foundation

/// The purchasable celebrity packs. Membership is matched by normalized name,
/// so bundled, Base44 and admin copies of the same celebrity all resolve to one
/// pack. Locked packs are excluded from the free rotation until purchased.
nonisolated enum PackCatalog {
    nonisolated struct Pack: Identifiable {
        let id: String
        let title: String
        let emoji: String
        let tagline: String
        let names: Set<String>
    }

    static let packs: [Pack] = [
        Pack(id: "pack_music_1", title: "Music Icons Pack 1", emoji: "🎤", tagline: "Chart-toppers & legends", names: [
            "Adele", "Avril Lavigne", "Benson Boone", "Billie Eilish", "Bruno Mars", "Carrie Underwood",
            "Celine Dion", "Drake", "Dua Lipa", "Harry Styles", "Ice Cube", "Jay-Z", "Jennifer Lopez",
            "Kendrick Lamar", "Miley Cyrus", "Morgan Wallen", "Nicki Minaj", "Olivia Rodrigo",
            "Ozzy Osbourne", "Paul McCartney", "Pink", "Post Malone", "Sabrina Carpenter", "Snoop Dogg",
            "Taylor Swift"
        ]),
        Pack(id: "pack_music_2", title: "Music Icons Pack 2", emoji: "🎸", tagline: "Anthems & headliners", names: [
            "50 Cent", "Ariana Grande", "Beyoncé", "Blue Ivy Carter", "Cardi B", "Charlie Puth",
            "Doja Cat", "Ed Sheeran", "Gwen Stefani", "Hayley Williams", "John Legend", "Jon Bon Jovi",
            "Justin Bieber", "Kesha", "Lenny Kravitz", "Lil Wayne", "Luke Combs", "Megan Thee Stallion",
            "Mick Jagger", "Reba McEntire", "Rihanna", "Sam Smith", "Sting", "The Kid LAROI", "The Weeknd"
        ]),
        Pack(id: "pack_sports_1", title: "Sports Legends Pack 1", emoji: "🏆", tagline: "GOATs of every game", names: [
            "Aaron Rodgers", "Alex Morgan", "Bronny James", "Charles Leclerc", "Coco Gauff",
            "Conor McGregor", "Endrick", "Giannis Antetokounmpo", "Jude Bellingham",
            "Khabib Nurmagomedov", "Lamar Jackson", "Lewis Hamilton", "Max Verstappen",
            "Michael Jordan", "Neymar Jr.", "Nikola Jokić", "Peyton Manning", "Phil Mickelson",
            "Rafael Nadal", "Ronda Rousey", "Simone Biles", "Stephen Curry", "Tiger Woods",
            "Usain Bolt", "Victor Wembanyama"
        ]),
        Pack(id: "pack_sports_2", title: "Sports Legends Pack 2", emoji: "🥇", tagline: "Champions & rising stars", names: [
            "A'ja Wilson", "Angel Reese", "Anthony Edwards", "Breanna Stewart", "Carlos Alcaraz",
            "Cooper Flagg", "Cristiano Ronaldo Jr.", "David Beckham", "David Ortiz", "Eli Manning",
            "Ja Morant", "Joel Embiid", "Jon Jones", "Josh Allen", "Lamine Yamal", "Lando Norris",
            "LeBron James", "Luka Dončić", "Megan Rapinoe", "Mike Tyson", "Novak Djokovic",
            "Ronald Acuña Jr.", "Rory McIlroy", "Scottie Scheffler", "Kobe Bryant"
        ]),
        Pack(id: "pack_toons", title: "Toon Universe", emoji: "🎨", tagline: "Cartoons & anime faces", names: [
            "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck", "Dora the Explorer",
            "Elmo", "Eric Cartman", "Garfield", "Goku", "Gru", "Kermit the Frog", "Minion",
            "Monkey D. Luffy", "Mr. Krabs", "Naruto Uzumaki", "Patrick Star", "Perry the Platypus",
            "Pikachu", "Po", "Scrooge McDuck", "Shrek", "Squidward", "SpongeBob SquarePants", "Woody"
        ]),
        Pack(id: "pack_creators", title: "Reality & Web", emoji: "📺", tagline: "Creators & TV faces", names: [
            "A for Adley", "Addison Rae", "Anderson Cooper", "Bear Grylls", "Charli D'Amelio",
            "Elon Musk", "Gordon Ramsay", "Guy Fieri", "Howie Mandel", "JoJo Siwa", "Khaby Lame",
            "Mackenzie Ziegler", "Mark Cuban", "Martha Stewart", "Mike Rowe", "MrBeast",
            "Oprah Winfrey", "Pat Sajak", "PewDiePie", "Pokimane", "Simon Cowell", "Skai Jackson",
            "Tucker Carlson", "Valkyrae", "Vanna White"
        ]),
        Pack(id: "pack_movies", title: "Movie Icons", emoji: "🎬", tagline: "Blockbuster legends", names: [
            "Angelina Jolie", "Anne Hathaway", "Arnold Schwarzenegger", "Brad Pitt", "Chris Evans",
            "Chris Hemsworth", "Chris Pratt", "Dwayne Johnson", "Emma Watson", "Hugh Jackman",
            "Jackie Chan", "Jennifer Lawrence", "Johnny Depp", "Julia Roberts", "Keanu Reeves",
            "Leonardo DiCaprio", "Margot Robbie", "Robert Downey Jr.", "Ryan Reynolds",
            "Scarlett Johansson", "Sylvester Stallone", "Tom Cruise", "Tom Hanks", "Will Smith",
            "Zendaya"
        ])
    ]

    /// Normalized celebrity name → pack id, built once.
    private static let lookup: [String: String] = {
        var map: [String: String] = [:]
        for pack in packs {
            for name in pack.names { map[normalized(name)] = pack.id }
        }
        return map
    }()

    /// Case-, diacritic- and punctuation-tolerant name key ("* Scrooge McDuck" == "Scrooge McDuck").
    nonisolated static func normalized(_ name: String) -> String {
        var value = name.trimmingCharacters(in: .whitespacesAndNewlines)
        while value.hasPrefix("*") { value.removeFirst() }
        value = value.trimmingCharacters(in: .whitespacesAndNewlines)
        return value.folding(options: [.caseInsensitive, .diacriticInsensitive, .widthInsensitive], locale: nil)
    }

    /// The pack a celebrity belongs to, or nil when it is free content.
    nonisolated static func pack(containing name: String) -> Pack? {
        guard let id = lookup[normalized(name)] else { return nil }
        return packs.first { $0.id == id }
    }

    nonisolated static func pack(withID id: String) -> Pack? {
        packs.first { $0.id == id }
    }
}
