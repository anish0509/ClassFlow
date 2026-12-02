// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "ClassFlow",
    platforms: [
        .macOS(.v15),
        .iOS(.v18)
    ],
    products: [
        .executable(name: "ClassFlowPreview", targets: ["ClassFlowPreview"]),
        .library(name: "ClassFlow", targets: ["ClassFlow"])
    ],
    targets: [
        .target(
            name: "ClassFlow",
            path: "ClassFlow",
            exclude: ["Resources"]
        ),
        .executableTarget(
            name: "ClassFlowPreview",
            dependencies: ["ClassFlow"],
            path: "MacPreview"
        )
    ]
)
