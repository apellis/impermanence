//
//  DaysView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/5/23.
//

import SwiftUI
import Combine

struct DaysView: View {
    @Binding var days: [Day]
    @Environment(\.scenePhase) private var scenePhase
    @State private var isPresentingSettingsView = false
    @State private var undo: UndoAction?
    @State private var isPresentingNewDayView = false
    @State private var isPresentingQuickSit = false
    @State private var path: [UUID] = []
    @ObservedObject private var engine = BellEngine.shared
    let saveAction: ()->Void

    var body: some View {
        NavigationStack(path: $path) {
            List {
                VStack(alignment: .leading, spacing: 36) {
                    Text("Days")
                        .font(.system(.largeTitle, design: .serif))
                        .foregroundColor(Paper.ink)
                        .accessibilityAddTraits(.isHeader)
                    Text("Retreat schedules").paperLabel()
                }
                .listRowSeparator(.hidden)
                .listRowBackground(Color.clear)
                ForEach(days) { day in
                    NavigationLink(value: day.id) {
                        DayCardView(day: day)
                    }
                    .listRowBackground(Color.clear)
                    .listRowSeparatorTint(Paper.rule)
                }
                .onDelete { indices in
                    // Deletes at once; the toast offers Undo for a few seconds.
                    guard let index = indices.first, days.indices.contains(index) else { return }
                    let removed = days.remove(at: index)
                    undo = .deleted(removed.name, fallback: "Day deleted") {
                        days.insert(removed, at: min(index, days.count))
                    }
                }
                .onMove { from, to in
                    days.move(fromOffsets: from, toOffset: to)
                }
                if days.isEmpty {
                    Text("No days yet. Tap New Day to begin.")
                        .foregroundColor(Paper.muted)
                        .listRowBackground(Color.clear)
                        .listRowSeparator(.hidden)
                }
                Button {
                    isPresentingNewDayView = true
                } label: {
                    Label("New Day", systemImage: "plus")
                        .frame(minHeight: 44)
                }
                .buttonStyle(.borderless)
                .listRowBackground(Color.clear)
                .listRowSeparator(.hidden)
            }
            .listStyle(.plain)
            .scrollContentBackground(.hidden)
            .undoToast($undo)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                Button { isPresentingQuickSit = true } label: {
                    Label("Quick Sit", systemImage: "timer").paperAction()
                }
                .paperFooter()
            }
            .navigationTitle("")
            .paperScreen()
            .navigationDestination(for: UUID.self) { id in
                if let index = days.firstIndex(where: { $0.id == id }) {
                    DayDetailView(day: $days[index])
                }
            }
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button { isPresentingSettingsView = true } label: {
                        Image(systemName: "gearshape").foregroundColor(Paper.ink)
                    }
                    .accessibilityLabel("Settings")
                }
            }
            .sheet(isPresented: $isPresentingNewDayView) {
                NewDaySheet(days: $days, isPresentingNewDayView: $isPresentingNewDayView)
            }
            .sheet(isPresented: $isPresentingSettingsView) {
                SettingsView(days: $days, isPresentingSettingsView: $isPresentingSettingsView)
            }
            .sheet(isPresented: $isPresentingQuickSit) {
                QuickSitSheet(isPresented: $isPresentingQuickSit)
            }
            .onChange(of: scenePhase) { phase in
                if phase != .active { saveAction() }
            }
            .onReceive(engine.$resumedSession.compactMap { $0 }) { resumed in
                // iOS ended the app while a day or Quick Sit was being timed:
                // go back to that screen, where the bells already resumed.
                engine.resumedSession = nil
                switch resumed {
                case .day(let s):
                    path = [s.dayID]
                case .quickSit:
                    path = []
                    isPresentingQuickSit = true
                }
            }
        }
        .overlay(alignment: .bottomLeading) { BellEngineDebugStatus() }
    }
}

/// Visible only in UI tests: lets them check the bell engine's state.
struct BellEngineDebugStatus: View {
    @ObservedObject private var engine = BellEngine.shared

    var body: some View {
        if BellEngine.isUITesting {
            Text(engine.debugStatus)
                .font(.caption2)
                .padding(4)
                .accessibilityIdentifier("bellEngineStatus")
        }
    }
}


struct DaysView_Previews: PreviewProvider {
    static var previews: some View {
        DaysView(days: .constant([Day.openingDay, Day.fullDay]), saveAction: {})
    }
}
