//
//  ImpermanenceApp.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/5/23.
//

import SwiftUI
import UIKit
import UserNotifications
import UniformTypeIdentifiers

final class AppDelegate: NSObject, UIApplicationDelegate {
    private let notificationPresenter = BellNotificationPresenter()

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = notificationPresenter
        return true
    }

    func applicationWillTerminate(_ application: UIApplication) {
        // Swiping the app away ends any timing session and its bells.
        MainActor.assumeIsolated {
            BellEngine.shared.appWillTerminate()
        }
    }
}

@main
struct ImpermanenceApp : App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @StateObject private var store = DayStore()
    @State private var persistenceErrorMessage: String?
    @State private var pendingSaveTask: Task<Void, Never>?
    @State private var isExportingUnreadableFile = false

    var body: some Scene {
        WindowGroup {
            DaysView(days: $store.days, saveAction: saveDays)
                .environmentObject(store)
                .tint(Paper.accent)
                .task {
                    await loadDays()
                }
                .onReceive(store.$days.dropFirst()) { _ in
                    scheduleSaveDays()
                }
                .onDisappear {
                    pendingSaveTask?.cancel()
                }
                .alert("Unable to Access Saved Data",
                       isPresented: isShowingPersistenceError,
                       actions: {
                           if store.unreadableFile != nil {
                               Button("Save a Copy") {
                                   persistenceErrorMessage = nil
                                   isExportingUnreadableFile = true
                               }
                           }
                           Button("OK", role: .cancel) {
                               persistenceErrorMessage = nil
                           }
                       },
                       message: {
                           Text(persistenceErrorMessage ?? "An unknown error occurred.")
                       })
                .fileExporter(isPresented: $isExportingUnreadableFile,
                              document: RawFileDocument(url: store.unreadableFile),
                              contentType: .data,
                              defaultFilename: "impermanence-unreadable-days") { result in
                    switch result {
                    case .success: store.didExportRecovery()
                    case .failure(let error): persistenceErrorMessage = error.localizedDescription
                    }
                }
        }
    }

    private var isShowingPersistenceError: Binding<Bool> {
        Binding(
            get: { persistenceErrorMessage != nil },
            set: { isPresented in
                if !isPresented {
                    persistenceErrorMessage = nil
                }
            }
        )
    }

    private func loadDays() async {
        do {
            try await store.load()
        } catch {
            persistenceErrorMessage = error.localizedDescription
        }
        let store = self.store
        BellEngine.shared.dayProvider = { id in store.days.first { $0.id == id } }
        await BellEngine.shared.resumeOrCleanUp()
    }

    private func saveDays() {
        // After an unreadable file, nothing is saved until the user adds a
        // day (the unreadable file is kept as a copy either way).
        if store.unreadableFile != nil && store.days.isEmpty { return }
        let snapshot = store.days
        Task {
            do {
                try await store.save(days: snapshot)
            } catch {
                persistenceErrorMessage = "Failed to save changes. \(error.localizedDescription)"
            }
        }
    }

    private func scheduleSaveDays() {
        pendingSaveTask?.cancel()
        pendingSaveTask = Task {
            try? await Task.sleep(nanoseconds: 300_000_000)
            guard !Task.isCancelled else { return }
            saveDays()
        }
    }
}

/// The bytes of a file, for "Save a Copy" of an unreadable days file.
struct RawFileDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.data] }
    private let source: URL?
    private let data: Data?

    init(url: URL?) {
        source = url
        data = nil
    }

    init(configuration: ReadConfiguration) throws {
        source = nil
        data = configuration.file.regularFileContents
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        if let source { return FileWrapper(regularFileWithContents: try Data(contentsOf: source)) }
        guard let data else { throw CocoaError(.fileReadCorruptFile) }
        return FileWrapper(regularFileWithContents: data)
    }
}
