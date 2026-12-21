//
//  DayActiveView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/12/23.
//

import SwiftUI
import UIKit

struct DayActiveView: View {
    @Binding var day: Day
    @StateObject private var dayTimer: DayTimer
    @State private var showPast = false
    @ObservedObject private var engine = BellEngine.shared
    @Environment(\.scenePhase) private var scenePhase

    @AppStorage("loopDays") private var loopDaysSetting = true
    @AppStorage("use24HourClock") private var use24HourClock = false
    @AppStorage("keepScreenAwakeDuringActiveDay") private var keepScreenAwakeDuringActiveDay = true

    private struct ScheduleRowData: Identifiable, Equatable {
        let id: UUID
        let segment: Day.Segment
        let startTime: Date
        let endTime: Date
        let bell: Bell
    }

    /// Equatable, so the once-a-second countdown doesn't rebuild the whole
    /// schedule: it redraws only when a row or the highlight changes.
    private struct ScheduleListView: View, Equatable {
        let rows: [ScheduleRowData]
        let use24HourClock: Bool
        let highlightedIndex: Int
        let showPast: Bool

        var body: some View {
            let hidePast = !showPast && rows.indices.contains(highlightedIndex)
            let first = hidePast ? highlightedIndex : 0
            LazyVStack(spacing: 0) {
                ForEach(Array(rows.enumerated().dropFirst(first)), id: \.element.id) { index, row in
                    SegmentCardView(segment: row.segment, startTime: row.startTime, endTime: row.endTime,
                                    bell: row.bell, use24HourClock: use24HourClock,
                                    highlighted: index == highlightedIndex)
                }
            }
        }
    }

    init(day: Binding<Day>) {
        self._day = day
        let storedLoopSetting = UserDefaults.standard.object(forKey: "loopDays") == nil
            ? true
            : UserDefaults.standard.bool(forKey: "loopDays")
        _dayTimer = StateObject(wrappedValue: DayTimer(day: day.wrappedValue, loopDays: storedLoopSetting))
    }

    /// VoiceOver users hear when a new segment begins.
    private func announceSegment(at index: Int) {
        guard UIAccessibility.isVoiceOverRunning, day.segments.indices.contains(index) else { return }
        let name = day.segments[index].name
        UIAccessibility.post(notification: .announcement,
                             argument: name.isEmpty ? "Next segment" : "Now: \(name)")
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                activeSummary
                BellWarningsView(engine: engine)
                Divider()
                HStack {
                    Text("Schedule").paperLabel()
                    Spacer()
                    if dayTimer.segmentIndex > 0 && day.segments.indices.contains(dayTimer.segmentIndex) {
                        Button(showPast ? "Hide past" : "Show past") { showPast.toggle() }
                            .font(.subheadline)
                            .frame(minHeight: 44)
                    }
                }
                ScheduleListView(rows: scheduleRows, use24HourClock: use24HourClock,
                                 highlightedIndex: dayTimer.segmentIndex, showPast: showPast)
                    .equatable()
            }
            .padding(22)
        }
        .foregroundColor(Paper.ink)
        .safeAreaInset(edge: .bottom, spacing: 0) { bellMenu.paperFooter() }
        .paperScreen()
        .onAppear {
            // Being on this screen is "timing this day": start the bell
            // session, or rejoin it if it is already running (resumed at launch).
            let anchor = engine.startOrResumeDay(dayTimer.day, loopDays: loopDaysSetting)
            dayTimer.attach(anchor: anchor)
            dayTimer.loopDays = loopDaysSetting
            dayTimer.start()
            updateIdleTimerBehavior()
        }
        .onDisappear {
            // Leaving this screen ends the session: no more bells.
            dayTimer.stop()
            engine.endSession()
            UIApplication.shared.isIdleTimerDisabled = false
        }
        .onChange(of: scenePhase) { phase in
            // The display needs no updates while nobody can see it. Bells
            // don't depend on this timer: BellEngine keeps its own.
            if phase == .active { dayTimer.start() } else { dayTimer.stop() }
        }
        .onChange(of: loopDaysSetting) { newValue in
            dayTimer.loopDays = newValue
            engine.setLoopDays(newValue)
        }
        .onChange(of: keepScreenAwakeDuringActiveDay) { _ in
            updateIdleTimerBehavior()
        }
        .onChange(of: dayTimer.segmentIndex) { index in
            updateIdleTimerBehavior()
            announceSegment(at: index)
        }
    }

    private var bellMenu: some View {
        Menu {
            Button {
                engine.ringNow(day.manualBell)
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "play.circle")
                    Text("Ring now")
                }
            }

            Section("Manual bell sound") {
                Picker("Sound", selection: $day.manualBell.soundId) {
                    ForEach(BellCatalog.sounds) { sound in
                        Text(sound.displayName).tag(sound.id)
                    }
                }
                .pickerStyle(.automatic)
            }

            Section("Chimes") {
                Stepper(value: $day.manualBell.numRings, in: 1...12) {
                    HStack(spacing: 6) {
                        Image(systemName: "bell")
                        Text("Chimes: \(day.manualBell.numRings)")
                    }
                }
            }
        } label: {
            Label("Bell controls", systemImage: "bell").paperAction(outlined: true)
        }
        .accessibilityLabel("Manual bell controls")
    }

    private var scheduleRows: [ScheduleRowData] {
        guard let occurrence = dayTimer.progress.occurrence,
              occurrence.segments.count == dayTimer.day.segments.count else { return [] }
        return dayTimer.day.segments.enumerated().map { index, segment in
            ScheduleRowData(id: segment.id,
                            segment: segment,
                            startTime: occurrence.segments[index].start,
                            endTime: occurrence.segments[index].end,
                            bell: segment.resolvedEndBell(defaultBell: dayTimer.day.defaultBell))
        }
    }

    private var activeSummary: some View {
        let progress = dayTimer.progress
        return VStack(alignment: .leading, spacing: 14) {
            Text(segmentTitle).font(.system(.largeTitle, design: .serif))
            if let elapsed = progress.elapsed, let remaining = progress.remaining {
                let time = TimeFormatting.formattedDuration(from: remaining.rounded(.up))
                Text(time)
                    .font(.system(size: 52, design: .serif))
                    .monospacedDigit()
                    .minimumScaleFactor(0.5)
                    .lineLimit(1)
                    .accessibilityLabel("Remaining \(time). Elapsed \(TimeFormatting.formattedDuration(from: elapsed)).")
                ProgressView(value: elapsed, total: max(1, elapsed + remaining))
                    .accessibilityHidden(true)
            }
            if let next = nextBell {
                let time = TimeFormatting.formattedTime(from: next, use24HourClock: use24HourClock)
                let suffix = Calendar.current.isDateInTomorrow(next) ? " tomorrow" : ""
                Text("Next bell at \(time)\(suffix)").font(.subheadline)
            }
        }
        .padding(.top, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var nextBell: Date? {
        let progress = dayTimer.progress
        if let next = progress.nextBell { return next }
        guard case .complete = progress.status, loopDaysSetting,
              let occurrence = progress.occurrence else { return nil }
        let calendar = Calendar.autoupdatingCurrent
        let following = occurrence.date.adding(days: 1, calendar: calendar)
        let nextDay = DaySchedule.occurrence(of: day, on: following, calendar: calendar)
        return DaySchedule.events(for: nextDay, of: day).first { $0.instant > occurrence.end }?.instant
    }

    private var segmentTitle: String {
        switch dayTimer.progress.status {
        case .empty: return "Empty day"
        case .queued: return "Day queued"
        case .running(let index):
            let name = dayTimer.day.segments[index].name
            return name.isEmpty ? "Untitled segment" : name
        case .complete: return "Complete"
        }
    }

    private func updateIdleTimerBehavior() {
        let active: Bool
        switch dayTimer.progress.status {
        case .queued, .running: active = true
        case .empty, .complete: active = false
        }
        UIApplication.shared.isIdleTimerDisabled = keepScreenAwakeDuringActiveDay && active
    }
}

/// Tells the user when something outside the app could keep bells from
/// being heard.
struct BellWarningsView: View {
    @ObservedObject var engine: BellEngine

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if !engine.notificationsAllowed {
                warning("Notifications are off. Bells ring while Impermanence is running, but not if iOS stops it.",
                        systemImage: "bell.slash", openSettings: true)
            } else if !engine.notificationSoundsOn {
                warning("Notification sounds are off. Bells ring while Impermanence is running, but not if iOS stops it.",
                        systemImage: "speaker.slash", openSettings: true)
            } else if !engine.timeSensitiveOn {
                warning("Time Sensitive notifications are off, so a Focus could hold back bells if iOS stops Impermanence.",
                        systemImage: "moon", openSettings: true)
            }
            if engine.outputVolume < 0.2 {
                warning("Volume is very low. Turn it up to hear the bells.", systemImage: "speaker.wave.1", openSettings: false)
            }
            if engine.usingHeadphones {
                HeadphonesNotice()
            }
        }
    }

    @ViewBuilder
    private func warning(_ text: String, systemImage: String, openSettings: Bool) -> some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: systemImage)
            VStack(alignment: .leading, spacing: 4) {
                Text(text).font(.footnote)
                if openSettings {
                    Button("Open Settings") {
                        if let url = URL(string: UIApplication.openNotificationSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    }
                    .font(.footnote.weight(.semibold))
                }
            }
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Paper.wash)
        .foregroundColor(Paper.ink)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .accessibilityElement(children: .combine)
    }
}

struct DayActiveView_Previews: PreviewProvider {
    static var previews: some View {
        DayActiveView(day: .constant(Day.fullDay))
    }
}

/// A small headphones icon while bells play in headphones. Tapping it says
/// what that means (docs/BEHAVIOR.md 1.4).
struct HeadphonesNotice: View {
    @State private var isExplaining = false

    var body: some View {
        Button {
            withAnimation(.easeInOut(duration: 0.2)) { isExplaining.toggle() }
        } label: {
            HStack(spacing: 6) {
                Image(systemName: "headphones")
                if isExplaining {
                    Text("Bells play only in the headphones.")
                        .font(.footnote)
                }
            }
            .font(.footnote.weight(.semibold))
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(.thinMaterial, in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Bells play only in the headphones")
        .accessibilityIdentifier("headphonesNotice")
    }
}
