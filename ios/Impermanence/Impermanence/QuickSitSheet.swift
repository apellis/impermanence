import SwiftUI
import UIKit

struct QuickSitSheet: View {
    @Binding var isPresented: Bool
    @ObservedObject private var engine = BellEngine.shared

    @State private var minutes: Int = 15
    @State private var secondsRemaining: Int = 0
    @State private var selectedBell = BellCatalog.defaultSound.id
    @State private var startChimes = 1
    @State private var endChimes = 1
    @State private var timer: Timer?
    @State private var showBells = false
    /// The running sit, if any. Its bells are rung by BellEngine; this view
    /// only shows progress.
    @State private var running: TimingSession.QuickSitSession?
    /// Set when the sit reached its end on its own, so closing the sheet
    /// lets the end chimes finish instead of cancelling them.
    @State private var completed = false

    private var isRunning: Bool { running != nil }
    private var totalSeconds: Int { running?.durationSeconds ?? minutes * 60 }
    private let presetDurations = [5, 10, 15, 20, 30, 45, 60, 75, 90, 120, 150, 180]

    var body: some View {
        NavigationStack {
            Group {
                if isRunning {
                    runningView
                } else {
                    setupForm
                }
            }
            .navigationTitle("Quick Sit")
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if isRunning {
                    Button(action: stopTimer) {
                        Text("Cancel").paperAction(outlined: true)
                    }
                    .frame(maxWidth: 200)
                    .paperFooter()
                } else {
                    Button(action: startSession) {
                        Label("Start", systemImage: "play.fill").paperAction()
                    }
                    .paperFooter()
                }
            }
            .paperScreen()
            .toolbar {
                if !isRunning {
                    ToolbarItem(placement: .cancellationAction) {
                        Button { isPresented = false } label: {
                            Image(systemName: "chevron.left")
                        }
                        .accessibilityLabel("Close")
                    }
                }
            }
            .interactiveDismissDisabled(isRunning)
            .overlay(alignment: .bottomLeading) { BellEngineDebugStatus() }
            .onDisappear {
                // Leaving Quick Sit ends it: no more bells. A sit that just
                // completed keeps its end chimes.
                timer?.invalidate()
                timer = nil
                if isRunning && !completed {
                    engine.endSession()
                }
            }
            .onAppear {
                if case .quickSit(let s)? = engine.session {
                    // Resumed after iOS ended the app mid-sit.
                    attach(to: s)
                } else {
                    selectedBell = BellCatalog.defaultSound.id
                    startChimes = 1
                    endChimes = 1
                }
            }
        }
    }

    /// While the sit runs: a live countdown and progress ring, nothing to fiddle with.
    private var runningView: some View {
        GeometryReader { proxy in
            ScrollView {
                VStack(spacing: 16) {
                    Spacer(minLength: 16)
                    ZStack {
                        Circle().stroke(Paper.rule, lineWidth: 3)
                        Circle().trim(from: 0, to: progress)
                            .stroke(Paper.accent, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                            .animation(.linear(duration: 0.25), value: progress)
                        VStack(spacing: 10) {
                            Text("Time remaining").paperLabel()
                                .accessibilityLabel("Time remaining")
                            Text(TimeFormatting.formattedDuration(from: TimeInterval(secondsRemaining)))
                                .font(.system(size: 46, design: .serif))
                                .monospacedDigit()
                                .minimumScaleFactor(0.5)
                                .lineLimit(1)
                                .foregroundColor(Paper.ink)
                        }
                        .padding(20)
                    }
                    .aspectRatio(1, contentMode: .fit)
                    .frame(maxWidth: min(320, max(210, proxy.size.height - 68)))
                    .padding(.horizontal, 12)
                    BellWarningsView(engine: engine)
                    Spacer(minLength: 16)
                }
                .frame(maxWidth: .infinity, minHeight: proxy.size.height)
                .padding(.horizontal, 22)
            }
        }
    }

    private var setupForm: some View {
        ScrollView {
            VStack(spacing: 28) {
                Text("Duration").paperLabel()
                HStack {
                    adjustButton(delta: -1)
                    Text("\(minutes) min")
                        .font(.system(size: 40, design: .serif))
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .frame(maxWidth: .infinity)
                        .accessibilityLabel(Text("^[\(minutes) minute](inflect: true)"))
                        .accessibilityAction(named: "Subtract 5 minutes") { adjustMinutes(by: -5) }
                        .accessibilityAction(named: "Add 5 minutes") { adjustMinutes(by: 5) }
                    adjustButton(delta: 1)
                }
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(presetDurations, id: \.self) { preset in
                            presetButton(for: preset)
                        }
                    }
                }
                VStack(spacing: 14) {
                    Divider()
                    DisclosureGroup(isExpanded: $showBells) {
                        bellOptions
                    } label: {
                        ViewThatFits(in: .horizontal) {
                            HStack {
                                Text(BellCatalog.sound(for: selectedBell).displayName).fixedSize()
                                Spacer()
                                chimeSummary.fixedSize()
                            }
                            VStack(alignment: .leading) {
                                Text(BellCatalog.sound(for: selectedBell).displayName)
                                chimeSummary
                            }
                        }
                        .frame(minHeight: 44)
                    }
                    Divider()
                }
                BellWarningsView(engine: engine)
            }
            .foregroundColor(Paper.ink)
            .padding(22)
        }
    }

    private var chimeSummary: some View {
        Text("\(startChimes) at start · \(endChimes) at end")
            .font(.footnote)
            .foregroundColor(Paper.muted)
    }

    private var bellOptions: some View {
        VStack(spacing: 12) {
            if BellCatalog.sounds.count > 1 {
                Picker("Sound", selection: $selectedBell) {
                    ForEach(BellCatalog.sounds) { sound in
                        Text(sound.displayName).tag(sound.id)
                    }
                }
            }
            Stepper("Start chimes: \(startChimes)", value: $startChimes, in: 1...12)
            Stepper("End chimes: \(endChimes)", value: $endChimes, in: 1...12)
        }
        .padding(.vertical, 12)
    }

    private func adjustMinutes(by delta: Int) {
        minutes = max(1, min(180, minutes + delta))
    }

    private func presetButton(for preset: Int) -> some View {
        let chosen = minutes == preset
        return Button { minutes = preset } label: {
            Text("\(preset)")
                .foregroundColor(chosen ? Paper.inverse : Paper.ink)
                .frame(minWidth: 56, minHeight: 46)
                .background(chosen ? Paper.accent : Paper.wash, in: RoundedRectangle(cornerRadius: 11))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Set quick sit to \(preset) minutes")
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }

    private func adjustButton(delta: Int) -> some View {
        Button { adjustMinutes(by: delta) } label: {
            Image(systemName: delta < 0 ? "minus" : "plus")
                .frame(width: 48, height: 48)
                .overlay(Circle().stroke(Paper.rule))
                .contentShape(Circle())
        }
        .disabled(delta < 0 ? minutes == 1 : minutes == 180)
        .accessibilityLabel(delta < 0 ? "Subtract one minute" : "Add one minute")
    }

    private var progress: Double {
        guard totalSeconds > 0 else { return 0 }
        return Double(totalSeconds - secondsRemaining) / Double(totalSeconds)
    }

    private func startSession() {
        completed = false
        let session = engine.startQuickSit(minutes: minutes, soundId: selectedBell,
                                           startChimes: startChimes, endChimes: endChimes)
        attach(to: session)
    }

    private func attach(to session: TimingSession.QuickSitSession) {
        running = session
        minutes = session.durationSeconds / 60
        selectedBell = session.soundId
        startChimes = session.startChimes
        endChimes = session.endChimes
        refreshRemaining()
        timer?.invalidate()
        let t = Timer(timeInterval: 0.25, repeats: true) { _ in
            // Nothing to show while the app is in the background; it catches
            // up from the wall clock when it returns. Bells don't use this.
            guard UIApplication.shared.applicationState != .background else { return }
            refreshRemaining()
        }
        t.tolerance = 0.05
        RunLoop.main.add(t, forMode: .common)
        timer = t
    }

    /// Remaining time always comes from the wall clock, so it never drifts
    /// and is right after the app was in the background.
    private func refreshRemaining() {
        guard let running else { return }
        let remaining = running.endsAt.timeIntervalSinceNow
        let shown = max(0, Int(remaining.rounded(.up)))
        if shown != secondsRemaining { secondsRemaining = shown }
        if remaining <= 0 {
            finishSession()
        }
    }

    private func finishSession() {
        // BellEngine rings the end chimes and then ends the session itself.
        completed = true
        timer?.invalidate()
        timer = nil
        running = nil
        isPresented = false
    }

    private func stopTimer() {
        timer?.invalidate()
        timer = nil
        if isRunning {
            engine.endSession()
        }
        running = nil
        completed = false
    }
}

struct QuickSitSheet_Previews: PreviewProvider {
    static var previews: some View {
        QuickSitSheet(isPresented: .constant(true))
    }
}
