//
//  DayDetailView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/12/23.
//

import SwiftUI

struct DayDetailView: View {
    @Binding var day: Day

    let calendar: Calendar = Calendar.current
    @AppStorage("use24HourClock") private var use24HourClock = false

    @State private var editingDay = Day.emptyDay
    @State private var isPresentingEditView = false
    @State private var isPresentingActiveDay = false

    init(day: Binding<Day>) {
        self._day = day
    }

    var body: some View {
        detailList
            // Timing a day is a focused task: it fills the screen, and End Day
            // is the way out. Ending is cheap, since starting the same day
            // again resumes it (bells follow the clock).
            .fullScreenCover(isPresented: $isPresentingActiveDay) {
                NavigationStack {
                    DayActiveView(day: $day)
                        .navigationTitle(day.name)
                        .toolbar {
                            ToolbarItem(placement: .navigationBarTrailing) {
                                Button("End Day") {
                                    // End first, so this view's onAppear
                                    // can't reopen the screen it is leaving.
                                    BellEngine.shared.endSession()
                                    isPresentingActiveDay = false
                                }
                            }
                        }
                }
            }
        .navigationTitle(day.name)
        .paperScreen()
        .onAppear {
            // A day session resumed at launch reopens its active screen.
            if case .day(let s)? = BellEngine.shared.session, s.dayID == day.id {
                isPresentingActiveDay = true
            }
        }
        .sheet(isPresented: $isPresentingEditView) {
            DayEditorSheet(title: day.name, confirmTitle: "Done", original: editingDay) { edited in
                day = edited
                isPresentingEditView = false
            } onCancel: {
                isPresentingEditView = false
            }
        }
    }

    private var detailList: some View {
        let schedules = day.segmentStartEndTimes

        let start = TimeFormatting.formattedTime(from: schedules.first?.0 ?? day.startTimeAsDate, use24HourClock: use24HourClock)
        let end = TimeFormatting.formattedTime(from: schedules.last?.1 ?? day.startTimeAsDate, use24HourClock: use24HourClock)
        return ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                HStack {
                    Circle().fill(day.theme.mainColor).frame(width: 13, height: 13)
                    Text(day.theme.name).paperLabel()
                }
                Text("\(start) – \(end)")
                    .font(.system(.title2, design: .serif))
                    .padding(.vertical, 10)
                Text("^[\(day.segments.count) segment](inflect: true) · Starts with ^[\(day.startBell.numRings) chime](inflect: true)")
                    .font(.subheadline)
                    .foregroundColor(Paper.muted)
                Divider().padding(.top, 26)
                Text("Schedule").paperLabel().padding(.vertical, 18)
                ForEach(day.segments.indices, id: \.self) { index in
                    let segment = day.segments[index]
                    SegmentCardView(segment: segment, startTime: schedules[index].0, endTime: schedules[index].1,
                                    bell: segment.resolvedEndBell(defaultBell: day.defaultBell),
                                    use24HourClock: use24HourClock)
                }
            }
            .padding(22)
        }
        .foregroundColor(Paper.ink)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button { isPresentingActiveDay = true } label: {
                Label("Start or Resume Day", systemImage: "play.fill").paperAction()
            }
            .paperFooter()
        }
        .toolbar {
            Button("Edit") {
                editingDay = day
                isPresentingEditView = true
            }
        }
    }
}

struct DayDetailView_Previews: PreviewProvider {
    static var previews: some View {
        NavigationStack {
            DayDetailView(day: .constant(Day.fullDay))
        }
    }
}
