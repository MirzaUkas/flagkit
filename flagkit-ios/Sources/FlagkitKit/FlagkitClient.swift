import Foundation

public struct Flag: Decodable, Equatable, Sendable {
    public let key: String
    public let enabled: Bool
    public let value: String
    public let reason: String
    public let variation: String?
}

public struct IdentityFlags: Decodable, Equatable, Sendable {
    public let identityId: String
    public let identifier: String
    public let flags: [Flag]
}

public enum Sse {
    public static func refetchRequired(event: String) -> Bool {
        event == "environment_updated"
    }

    public static func flags(fromEventData data: String) -> [Flag] {
        _ = data
        return []
    }
}

public struct FlagkitError: Error, LocalizedError, Sendable {
    public let message: String
    public var errorDescription: String? { message }
}

public struct FlagkitClient: Sendable {
    public let baseURL: URL
    public let environmentKey: String
    private let session: URLSession

    public init(baseURL: URL, environmentKey: String, session: URLSession = .shared) {
        self.baseURL = baseURL
        self.environmentKey = environmentKey
        self.session = session
    }

    public func getFeatureFlags() async throws -> [Flag] {
        try await send(path: "/api/v1/flags", method: "GET", body: nil)
    }

    public func getIdentityFlags(identifier: String, traits: [String: String] = [:]) async throws -> IdentityFlags {
        let payload: [String: Any] = ["identifier": identifier, "traits": traits]
        let body = try JSONSerialization.data(withJSONObject: payload)
        return try await send(path: "/api/v1/identities", method: "POST", body: body)
    }

    public func setTrait(identifier: String, key: String, value: String) async throws -> IdentityFlags {
        try await getIdentityFlags(identifier: identifier, traits: [key: value])
    }

    public func postAnalytics(_ counts: [String: Int]) async throws {
        let body = try JSONSerialization.data(withJSONObject: ["flags": counts])
        let _: Empty = try await send(path: "/api/v1/analytics/flags", method: "POST", body: body)
    }

    public func updatedAt(fromEventData data: String) -> Int? {
        guard let json = try? JSONSerialization.jsonObject(with: Data(data.utf8)) as? [String: Any],
              json["key"] == nil,
              let updated = json["updated_at"] as? Int else {
            return nil
        }
        return updated
    }

    private func send<T: Decodable>(path: String, method: String, body: Data?) async throws -> T {
        var request = URLRequest(url: baseURL.appendingPathComponent(path.trimmingCharacters(in: CharacterSet(charactersIn: "/"))))
        if path.contains("/") {
            request.url = URL(string: baseURL.absoluteString.trimmingCharacters(in: CharacterSet(charactersIn: "/")) + path)
        }
        request.httpMethod = method
        request.setValue(environmentKey, forHTTPHeaderField: "X-Environment-Key")
        if let body {
            request.httpBody = body
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        let (data, response) = try await session.data(for: request)
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(status) else {
            let message = String(data: data, encoding: .utf8)?.trimmingCharacters(in: .whitespacesAndNewlines)
            throw FlagkitError(message: (message?.isEmpty == false) ? message! : "HTTP \(status)")
        }
        if T.self == Empty.self {
            return Empty() as! T
        }
        return try JSONDecoder().decode(T.self, from: data)
    }
}

private struct Empty: Decodable {
    init() {}
    init(from decoder: Decoder) throws {}
}
