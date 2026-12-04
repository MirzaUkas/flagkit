// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "flagkit-ios",
    platforms: [.macOS(.v13), .iOS(.v16)],
    products: [
        .library(name: "FlagkitKit", targets: ["FlagkitKit"]),
        .executable(name: "flagkit-ios-sample", targets: ["flagkit-ios-sample"]),
    ],
    targets: [
        .target(name: "FlagkitKit"),
        .executableTarget(name: "flagkit-ios-sample", dependencies: ["FlagkitKit"]),
        .testTarget(name: "FlagkitKitTests", dependencies: ["FlagkitKit"]),
    ]
)
