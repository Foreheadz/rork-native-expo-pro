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
        // Music and Sports were each two packs until 2026-12-09; the second halves
        // (pack_music_2, pack_sports_2) are retired and their owners are grandfathered
        // into the merged pack in StoreService. Less famous names moved to free play.
        Pack(id: "pack_music_1", title: "Music Icons", emoji: "🎤", tagline: "Chart-toppers & legends", names: [
            "Taylor Swift", "Beyoncé", "Rihanna", "Adele", "Billie Eilish", "Ariana Grande", "Drake",
            "Ed Sheeran", "Justin Bieber", "Bruno Mars", "Harry Styles", "The Weeknd", "Sabrina Carpenter",
            "Olivia Rodrigo", "Dua Lipa", "Miley Cyrus", "Post Malone", "Kendrick Lamar", "Jay-Z",
            "Snoop Dogg", "Nicki Minaj", "Jennifer Lopez", "Paul McCartney", "Celine Dion", "Cardi B"
        ]),
        Pack(id: "pack_sports_1", title: "Sports Legends", emoji: "🏆", tagline: "GOATs of every game", names: [
            "Michael Jordan", "LeBron James", "Kobe Bryant", "Tiger Woods", "Stephen Curry", "Simone Biles",
            "Usain Bolt", "Mike Tyson", "David Beckham", "Shohei Ohtani", "Peyton Manning", "Conor McGregor",
            "Rafael Nadal", "Novak Djokovic", "Neymar Jr.", "Lewis Hamilton", "Aaron Rodgers", "Josh Allen",
            "Lamar Jackson", "Giannis Antetokounmpo", "Angel Reese", "Coco Gauff", "Eli Manning",
            "Ronda Rousey", "Luka Dončić", "Alex Morgan"
        ]),
        Pack(id: "pack_toons", title: "Toon Universe", emoji: "🎨", tagline: "Cartoons & anime faces", names: [
            "Ash Ketchum", "Bender", "Bugs Bunny", "Charizard", "Daffy Duck", "Dora the Explorer",
            "Elmo", "Eric Cartman", "Garfield", "Goku", "Minion", "Ryder", "Vegeta",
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
        ]),
        Pack(
            id: "pack_screen_legends",
            title: "Screen Legends",
            emoji: "⭐",
            tagline: "Hollywood royalty",
            names: [
                "Al Pacino", "Robert De Niro", "Jack Nicholson", "Meryl Streep", "Morgan Freeman", "Clint Eastwood", "Sean Connery", "Helen Mirren", "Jodie Foster", "Sigourney Weaver", "Diane Lane", "Sally Field", "Gary Oldman", "Christopher Walken", "Ed Harris", "Tommy Lee Jones", "Ian McKellen", "Michelle Yeoh", "Viola Davis", "Cate Blanchett", "Nicole Kidman", "Kevin Costner", "Mel Gibson", "Dennis Quaid", "Tim Robbins", "Annette Bening", "Emma Thompson", "Sam Elliott"
            ]
        ),
        Pack(
            id: "pack_tv_favorites",
            title: "TV Favorites",
            emoji: "🛋️",
            tagline: "Binge-watch regulars",
            names: [
                "Jennifer Aniston", "Courteney Cox", "Lisa Kudrow", "Bryan Cranston", "Jason Bateman", "Steve Carell", "Tina Fey", "Jon Hamm", "Neil Patrick Harris", "Jason Segel", "Kristen Bell", "Tom Selleck", "Bob Saget", "Claire Danes", "Sarah Paulson", "Giancarlo Esposito", "David Harbour", "Norman Reedus", "Jon Bernthal", "Quinta Brunson", "Jeremy Allen White", "Ayo Edebiri", "Aubrey Plaza", "Bill Hader", "Andy Samberg", "Jason Sudeikis", "Ken Jeong", "Kristen Wiig"
            ]
        ),
        Pack(
            id: "pack_rising_stars",
            title: "Rising Stars",
            emoji: "🚀",
            tagline: "The new A-list",
            names: [
                "Timothée Chalamet", "Jenna Ortega", "Sydney Sweeney", "Jacob Elordi", "Austin Butler", "Florence Pugh", "Anya Taylor-Joy", "Glen Powell", "Millie Bobby Brown", "Finn Wolfhard", "Gaten Matarazzo", "Noah Schnapp", "Joe Keery", "Bella Ramsey", "Ana de Armas", "Saoirse Ronan", "Elle Fanning", "Dakota Johnson", "Taron Egerton", "Nicholas Hoult", "Daisy Ridley", "John Boyega", "Dylan O'Brien", "Lily Collins", "Daniel Kaluuya", "Lee Jung-jae", "Dev Patel", "Shailene Woodley"
            ]
        ),
        Pack(
            id: "pack_action_heroes",
            title: "Action Heroes",
            emoji: "💥",
            tagline: "Stunts, capes & car chases",
            names: [
                "Harrison Ford", "Bruce Willis", "Bruce Lee", "Jason Statham", "Vin Diesel", "Jean-Claude Van Damme", "Jason Momoa", "Henry Cavill", "Gal Gadot", "Tom Hardy", "Idris Elba", "Liam Neeson", "Daniel Craig", "Pierce Brosnan", "Christian Bale", "Mark Wahlberg", "Matt Damon", "Kurt Russell", "Samuel L. Jackson", "Russell Crowe", "Charlize Theron", "Halle Berry", "Zoe Saldaña", "Orlando Bloom", "Tom Holland", "Tom Hiddleston", "Mark Ruffalo", "Sebastian Stan"
            ]
        ),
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
