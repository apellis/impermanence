//
//  SettingsView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/15/23.
//

import SwiftUI
import UniformTypeIdentifiers

struct DayPlanExportDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }

    var days: [Day]

    init(days: [Day]) {
        self.days = days
    }

    init(configuration: ReadConfiguration) throws {
        let data = configuration.file.regularFileContents ?? Data()
        self.days = try PortableDayPlanCodec.importDays(from: data)
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        let data = try PortableDayPlanCodec.exportData(days: days)
        return FileWrapper(regularFileWithContents: data)
    }
}

struct SettingsView: View {
    @Binding var days: [Day]
    @Binding var isPresentingSettingsView: Bool

    @AppStorage("use24HourClock") private var use24HourClock = false
    @AppStorage("loopDays") private var loopDays = true
    @AppStorage("keepScreenAwakeDuringActiveDay") private var keepScreenAwakeDuringActiveDay = true
    @AppStorage(BellEngine.backupsWithoutTextKey) private var qaBackupsWithoutText = false
    @State private var isPresentingImporter = false
    @State private var isConfirmingImport = false
    @State private var pendingImport: [Day] = []
    @EnvironmentObject private var store: DayStore
    @State private var isPresentingExporter = false
    @State private var isExportingRecovery = false
    @State private var transferMessage: String?
    @State private var transferTitle = "Data Transfer"

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Toggle(isOn: $use24HourClock) {
                        Text("Use 24-hour clock")
                    }
                    Toggle(isOn: $loopDays) {
                        Text("Loop days at midnight")
                    }
                    Toggle(isOn: $keepScreenAwakeDuringActiveDay) {
                        Text("Keep screen awake during active day")
                    }
                }
                Section {
                    Button("Import Days") {
                        isPresentingImporter = true
                    }
                    .confirmationDialog("Replace all days?", isPresented: $isConfirmingImport, titleVisibility: .visible) {
                        Button("Replace", role: .destructive) {
                            let replacement = pendingImport
                            Task { @MainActor in
                                do {
                                    try await store.save(days: replacement)
                                    days = replacement
                                    transferTitle = "Import Complete"
                                    transferMessage = String(AttributedString(localized: "Imported ^[\(replacement.count) day](inflect: true).").characters)
                                } catch {
                                    transferTitle = "Import Failed"
                                    transferMessage = error.localizedDescription
                                }
                            }
                        }
                        Button("Cancel", role: .cancel) {}
                    } message: {
                        Text("Importing replaces all \(days.count) of your days with the \(pendingImport.count) in this file.")
                    }
                    Button("Export Days") {
                        isPresentingExporter = true
                    }
                    if let copy = store.recoveryCopy {
                        Button("Recover Saved Days") { isExportingRecovery = true }
                            .fileExporter(isPresented: $isExportingRecovery,
                                          document: RawFileDocument(url: copy),
                                          contentType: .data,
                                          defaultFilename: "impermanence-unreadable-days") { result in
                                switch result {
                                case .success: store.didExportRecovery()
                                case .failure(let error):
                                    transferTitle = "Export Failed"
                                    transferMessage = error.localizedDescription
                                }
                            }
                    }
                } header: {
                    Text("Data")
                } footer: {
                    Text("Import or export day plans as JSON.")
                }
                Section {
                    NavigationLink("About Impermanence") { AboutView() }
                }
                #if DEBUG
                Section {
                    Toggle("Backup notifications without text", isOn: $qaBackupsWithoutText)
                } header: {
                    Text("QA (Debug builds only)")
                } footer: {
                    Text("Takes effect for the next session. See docs/qa/ios.md.")
                }
                #endif
            }
            .scrollContentBackground(.hidden)
            .paperScreen()
            .navigationTitle("Settings")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") {
                        isPresentingSettingsView = false
                    }
                }
            }
            .fileImporter(
                isPresented: $isPresentingImporter,
                allowedContentTypes: [.json],
                allowsMultipleSelection: false
            ) { result in
                do {
                    guard let url = try result.get().first else { return }
                    let hasAccess = url.startAccessingSecurityScopedResource()
                    defer {
                        if hasAccess {
                            url.stopAccessingSecurityScopedResource()
                        }
                    }
                    let size = (try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize) ?? 0
                    guard size <= PortableDayPlanCodec.maxFileBytes else { throw PortableDayPlanCodec.ImportError.tooLarge }
                    let data = try Data(contentsOf: url)
                    pendingImport = try PortableDayPlanCodec.importDays(from: data)
                    isConfirmingImport = true
                } catch {
                    transferTitle = "Import Failed"
                    transferMessage = error.localizedDescription
                }
            }
            .fileExporter(
                isPresented: $isPresentingExporter,
                document: DayPlanExportDocument(days: days),
                contentType: .json,
                defaultFilename: exportFileName
            ) { result in
                do {
                    _ = try result.get()
                    transferTitle = "Export Complete"
                    transferMessage = String(AttributedString(localized: "Exported ^[\(days.count) day](inflect: true).").characters)
                } catch {
                    transferTitle = "Export Failed"
                    transferMessage = error.localizedDescription
                }
            }
            .alert(transferTitle, isPresented: transferAlertPresented) {
                Button("OK", role: .cancel) {
                    transferMessage = nil
                }
            } message: {
                Text(transferMessage ?? "An unknown data transfer error occurred.")
            }
        }
    }

    private var transferAlertPresented: Binding<Bool> {
        Binding(
            get: { transferMessage != nil },
            set: { isPresented in
                if !isPresented {
                    transferMessage = nil
                }
            }
        )
    }

    private var exportFileName: String {
        let formatter = DateFormatter()
        // Always Gregorian digits, whatever calendar the phone uses.
        formatter.calendar = Calendar(identifier: .gregorian)
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return "impermanence-days-\(formatter.string(from: Date()))"
    }
}

struct SettingsView_Previews: PreviewProvider {
    static var previews: some View {
        SettingsView(days: .constant([Day.openingDay]), isPresentingSettingsView: .constant(true)).environmentObject(DayStore())
    }
}
