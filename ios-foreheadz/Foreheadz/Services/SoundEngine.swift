import AVFoundation

/// Tiny synth for arcade feedback: ticks that intensify, win/lose stingers.
final class SoundEngine {
    static let shared = SoundEngine()

    private let engine = AVAudioEngine()
    private var players: [AVAudioPlayerNode] = []
    private var nextPlayer = 0
    private let format = AVAudioFormat(standardFormatWithSampleRate: 44_100, channels: 1)
    private var buffers: [String: AVAudioPCMBuffer] = [:]
    private var isReady = false

    private init() {
        do {
            try AVAudioSession.sharedInstance().setCategory(.ambient, options: [.mixWithOthers])
            try AVAudioSession.sharedInstance().setActive(true)
        } catch {
            print("Audio session unavailable")
        }
        guard let format else { return }
        for _ in 0..<5 {
            let node = AVAudioPlayerNode()
            engine.attach(node)
            engine.connect(node, to: engine.mainMixerNode, format: format)
            players.append(node)
        }
        engine.mainMixerNode.outputVolume = 0.55
        buildBuffers()
        do {
            try engine.start()
            players.forEach { $0.play() }
            isReady = true
        } catch {
            print("Audio engine failed to start")
        }
    }

    func warmUp() { _ = isReady }

    func tick(urgency: Double) {
        let key = urgency > 0.75 ? "tickHigh" : urgency > 0.45 ? "tickMid" : "tickLow"
        play(key)
    }
    func correct() { play("correct") }
    func wrong() { play("wrong") }
    func milestone() { play("milestone") }
    func highScore() { play("highScore") }
    func whoosh() { play("whoosh") }

    private func play(_ key: String) {
        guard isReady, let buffer = buffers[key], !players.isEmpty else { return }
        if !engine.isRunning { try? engine.start(); players.forEach { $0.play() } }
        let node = players[nextPlayer % players.count]
        nextPlayer += 1
        node.scheduleBuffer(buffer, at: nil, options: .interrupts)
        if !node.isPlaying { node.play() }
    }

    private struct Note { let freq: Double; let start: Double; let length: Double; var gain: Double = 0.5; var square: Bool = false; var slideTo: Double? = nil }

    private func buildBuffers() {
        buffers["tickLow"] = render([Note(freq: 880, start: 0, length: 0.05, gain: 0.25)])
        buffers["tickMid"] = render([Note(freq: 1_046, start: 0, length: 0.06, gain: 0.32), Note(freq: 523, start: 0, length: 0.08, gain: 0.2, square: true)])
        buffers["tickHigh"] = render([Note(freq: 1_318, start: 0, length: 0.07, gain: 0.38, square: true), Note(freq: 659, start: 0.0, length: 0.1, gain: 0.3)])
        buffers["correct"] = render([
            Note(freq: 659, start: 0, length: 0.1, gain: 0.4, square: true),
            Note(freq: 784, start: 0.08, length: 0.1, gain: 0.4, square: true),
            Note(freq: 1_046, start: 0.16, length: 0.28, gain: 0.45, square: true),
        ])
        buffers["wrong"] = render([
            Note(freq: 220, start: 0, length: 0.38, gain: 0.45, square: true, slideTo: 110),
            Note(freq: 233, start: 0, length: 0.38, gain: 0.3, square: true, slideTo: 116),
        ])
        buffers["milestone"] = render([
            Note(freq: 523, start: 0, length: 0.1, gain: 0.35, square: true),
            Note(freq: 659, start: 0.08, length: 0.1, gain: 0.35, square: true),
            Note(freq: 784, start: 0.16, length: 0.1, gain: 0.35, square: true),
            Note(freq: 1_046, start: 0.24, length: 0.1, gain: 0.35, square: true),
            Note(freq: 1_318, start: 0.32, length: 0.36, gain: 0.4, square: true),
        ])
        buffers["highScore"] = render([
            Note(freq: 784, start: 0, length: 0.14, gain: 0.35),
            Note(freq: 988, start: 0.12, length: 0.14, gain: 0.35),
            Note(freq: 1_175, start: 0.24, length: 0.14, gain: 0.35),
            Note(freq: 1_568, start: 0.36, length: 0.5, gain: 0.4),
        ])
        buffers["whoosh"] = render([Note(freq: 300, start: 0, length: 0.22, gain: 0.25, slideTo: 1_200)])
    }

    private func render(_ notes: [Note]) -> AVAudioPCMBuffer? {
        guard let format else { return nil }
        let sampleRate = format.sampleRate
        let total = (notes.map { $0.start + $0.length }.max() ?? 0.1) + 0.02
        let frames = AVAudioFrameCount(total * sampleRate)
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frames),
              let channel = buffer.floatChannelData?[0] else { return nil }
        buffer.frameLength = frames
        for i in 0..<Int(frames) { channel[i] = 0 }
        for note in notes {
            let startFrame = Int(note.start * sampleRate)
            let count = Int(note.length * sampleRate)
            var phase = 0.0
            for i in 0..<count {
                let index = startFrame + i
                guard index < Int(frames) else { break }
                let progress = Double(i) / Double(count)
                let freq = note.slideTo.map { note.freq + ($0 - note.freq) * progress } ?? note.freq
                phase += 2 * .pi * freq / sampleRate
                let raw = note.square ? (sin(phase) >= 0 ? 0.6 : -0.6) : sin(phase)
                let attack = min(1, Double(i) / (0.005 * sampleRate))
                let envelope = attack * pow(1 - progress, 1.6)
                channel[index] += Float(raw * envelope * note.gain * 0.5)
            }
        }
        return buffer
    }
}
