import SwiftUI
import shared

@main
struct iOSApp: App {
    init() {
        let koin = KoinHelperKt.doInitKoin()
        _ = koin
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
