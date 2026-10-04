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
        Pack(id: "pack_music", title: "Music Icons", emoji: "🎤", tagline: "Chart-toppers & legends", names: [
            "50 Cent", "Adele", "Ariana Grande", "Avril Lavigne", "Benson Boone", "Beyoncé",
            "Billie Eilish", "Blue Ivy Carter", "Bruno Mars", "Cardi B", "Carrie Underwood",
            "Charlie Puth", "Celine Dion", "Doja Cat", "Drake", "Dua Lipa", "Ed Sheeran",
            "Gwen Stefani", "Harry Styles", "Hayley Williams", "Ice Cube", "Jay-Z",
            "Jennifer Lopez", "John Legend", "Jon Bon Jovi", "Justin Bieber", "Kendrick Lamar",
            "Kesha", "Lenny Kravitz", "Lil Wayne", "Luke Combs", "Megan Thee Stallion",
            "Mick Jagger", "Miley Cyrus", "Morgan Wallen", "Nicki Minaj", "Olivia Rodrigo",
            "Ozzy Osbourne", "Paul McCartney", "Pink", "Post Malone", "Reba McEntire",
            "Rihanna", "Sabrina Carpenter", "Sam Smith", "Snoop Dogg", "Sting", "Taylor Swift",
            "The Kid LAROI", "The Weeknd"
        ]),
        Pack(id: "pack_sports", title: "Sports Legends", emoji: "🏆", tagline: "GOATs of every game", names: [
            "Aaron Rodgers", "Alex Morgan", "Angel Reese", "Anthony Edwards", "Breanna Stewart",
            "Bronny James", "Carlos Alcaraz", "Charles Leclerc", "Coco Gauff", "Conor McGregor",
            "Cooper Flagg", "Cristiano Ronaldo Jr.", "David Beckham", "David Ortiz", "Eli Manning",
            "Endrick", "Giannis Antetokounmpo", "Ja Morant", "Joel Embiid", "Jon Jones",
            "Josh Allen", "Jude Bellingham", "Khabib Nurmagomedov", "Kobe Bryant", "Lamine Yamal",
            "Lamar Jackson", "Lando Norris", "LeBron James", "Lewis Hamilton", "Luka Dončić",
            "Max Verstappen", "Megan Rapinoe", "Michael Jordan", "Mike Tyson", "Neymar Jr.",
            "Nikola Jokić", "Novak Djokovic", "Peyton Manning", "Phil Mickelson", "Rafael Nadal",
            "Ronald Acuña Jr.", "Ronda Rousey", "Rory McIlroy", "Scottie Scheffler", "Simone Biles",
            "Stephen Curry", "Tiger Woods", "Usain Bolt", "Victor Wembanyama"
        ]),
        Pack(id: "pack_toons", title: "Toon Universe", emoji: "🎨", tagline: "Cartoons & anime faces", names: [
            "Aang", "Alex the Lion", "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck",
            "Dexter", "Elmo", "Eric Cartman", "Eren Yeager", "Garfield", "Goku", "Gru",
            "Jimmy Neutron", "Johnny Bravo", "Kakashi Hatake", "Kermit the Frog", "Kim possible",
            "Kung Fu Panda Master Shifu", "Mater", "Minion", "Monkey D. Luffy", "Mr. Krabs",
            "Naruto Uzumaki", "Perry the Platypus", "Pikachu", "Po", "Sasuke Uchiha", "Scrooge McDuck",
            "Shrek", "SpongeBob SquarePants", "Stitch", "Tanjiro Kamado", "Timmy Turner", "Totoro",
            "Vegeta", "Woody", "squidward"
        ]),
        Pack(id: "pack_creators", title: "Reality & Web", emoji: "📺", tagline: "Creators & TV faces", names: [
            "A for Adley", "Addison Rae", "Anderson Cooper", "Bear Grylls", "Charli D'Amelio",
            "Chip Gaines", "Elon Musk", "Gordon Ramsay", "Guy Fieri", "Howie Mandel",
            "Jacob Sartorius", "JoJo Siwa", "Jules LeBlanc", "Khaby Lame", "Kylie Cantrall",
            "Mackenzie Ziegler", "Mark Cuban", "Martha Stewart", "Mike Rowe", "MrBeast",
            "Nidal Wonder", "Oprah Winfrey", "Pat Sajak", "PewDiePie", "Pokimane", "Simon Cowell",
            "Skai Jackson", "Tucker Carlson", "Valkyrae", "Vanna White"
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
