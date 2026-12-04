import FlagkitKit
import Foundation

let base = ProcessInfo.processInfo.environment["FLAGKIT_BASE_URL"] ?? "http://localhost:8080"
let key = ProcessInfo.processInfo.environment["FLAGKIT_ENVIRONMENT_KEY"] ?? ""
guard !key.isEmpty, let url = URL(string: base) else {
    fputs("Set FLAGKIT_BASE_URL and FLAGKIT_ENVIRONMENT_KEY\n", stderr)
    exit(0)
}
let client = FlagkitClient(baseURL: url, environmentKey: key)
let semaphore = DispatchSemaphore(value: 0)
let task = Task {
    do {
        let flags = try await client.getFeatureFlags()
        print(flags.map(\.key))
    } catch {
        fputs("\(error)\n", stderr)
    }
    semaphore.signal()
}
semaphore.wait()
_ = task
