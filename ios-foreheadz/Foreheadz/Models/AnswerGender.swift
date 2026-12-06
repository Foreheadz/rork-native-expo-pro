import Foundation

/// Groups faces for wrong-answer picking so men get men, women get women, and cartoon
/// characters get cartoon characters of the same sex. The feed only tags cartoons as
/// "animated", so female characters come from a known-names list (keep in sync with Android).
nonisolated enum AnswerGender {
    static let femaleCharacters: Set<String> = [
        "kim possible", "sailor moon", "usagi tsukino", "dora the explorer", "dora", "tina belcher",
        "linda belcher", "louise belcher", "vanellope von schweetz", "vanellope", "peppa pig",
        "hello kitty", "marge simpson", "lisa simpson", "maggie simpson", "lola bunny", "minnie mouse",
        "daisy duck", "elsa", "anna", "moana", "ariel", "mulan", "rapunzel", "merida", "cinderella",
        "belle", "jasmine", "tiana", "pocahontas", "snow white", "aurora", "raya", "mirabel",
        "judy hopps", "velma", "velma dinkley", "daphne", "daphne blake", "wonder woman",
        "princess peach", "princess zelda", "bluey", "bingo", "sandy cheeks", "pearl krabs",
        "karen plankton", "misty", "jessie", "bo peep", "nami", "nico robin", "sakura haruno",
        "hinata hyuga", "mikasa ackerman", "nezuko kamado", "bulma", "chi-chi", "katara", "toph",
        "azula", "korra", "lucy van pelt", "wilma flintstone", "betty rubble", "betty boop",
        "jessica rabbit", "princess bubblegum", "marceline", "blossom", "bubbles", "buttercup",
        "edna mode", "dory", "elastigirl", "violet parr", "boo", "agnes", "edith", "margo",
        "skye", "everest", "daria", "meg griffin", "lois griffin", "ms. frizzle", "doc mcstuffins",
        "sofia the first", "strawberry shortcake", "rainbow dash", "twilight sparkle", "pinkie pie",
        "fluttershy", "rarity", "applejack", "kiki", "chihiro", "ponyo", "san", "nausicaa",
        "she-ra", "starfire", "raven", "gwen stacy", "spider-gwen", "harley quinn", "catwoman",
        "riley", "joy", "sadness", "disgust", "anxiety", "mabel pines", "wendy corduroy",
        "star butterfly", "luz noceda", "amphibia anne", "anne boonchuy", "cheetara", "smurfette",
        "olive oyl", "minnie", "lightning", "chun-li", "samus aran", "lara croft",
    ]

    /// "male", "female", "animated-male" or "animated-female"; nil when the face has no gender.
    static func group(name: String, gender: String?) -> String? {
        switch gender?.lowercased() {
        case "male": return "male"
        case "female": return "female"
        case "animated": return femaleCharacters.contains(key(name)) ? "animated-female" : "animated-male"
        default: return nil
        }
    }

    /// "male" or "female" across humans and cartoons, used when a group runs short.
    static func sex(of group: String?) -> String? {
        guard let group else { return nil }
        return group.hasSuffix("female") ? "female" : "male"
    }

    private static func key(_ name: String) -> String {
        var trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        while trimmed.hasPrefix("*") { trimmed = String(trimmed.dropFirst()).trimmingCharacters(in: .whitespaces) }
        return trimmed.lowercased()
    }
}

extension Celebrity {
    nonisolated var answerGroup: String? { AnswerGender.group(name: name, gender: gender) }

    /// Wrong answers ordered: same group + category, same group, same sex, then anyone.
    nonisolated static func wrongAnswerTiers(for target: Celebrity, from others: [Celebrity]) -> [[Celebrity]] {
        let group = target.answerGroup
        let sex = AnswerGender.sex(of: group)
        var sameBoth: [Celebrity] = [], sameGroup: [Celebrity] = [], sameSex: [Celebrity] = [], rest: [Celebrity] = []
        for other in others {
            let otherGroup = other.answerGroup
            if otherGroup == group && other.category == target.category { sameBoth.append(other) }
            else if otherGroup == group { sameGroup.append(other) }
            else if sex != nil && AnswerGender.sex(of: otherGroup) == sex { sameSex.append(other) }
            else { rest.append(other) }
        }
        return [sameBoth, sameGroup, sameSex, rest]
    }
}
