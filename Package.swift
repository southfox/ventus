// swift-tools-version: 6.2
// The swift-tools-version declares the minimum version of Swift required to build this package.

//
//  Package.swift
//  Ventus package
//
//  Created by Javier Fuchs on 07/26/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import PackageDescription

let package = Package(
    name: "VentusPackage",
    defaultLocalization: "en",
    platforms: [
        .iOS(.v26),
        .macOS(.v26),
        .tvOS(.v26),
        .visionOS(.v26),
        .watchOS(.v26)
    ], products: [
        .library(
            name: "VentusProviders",
            targets: ["VentusProviders"]),
        .library(
            name: "VentusWidgets",
            targets: ["VentusWidgets"]),
        // Firebase stays outside the UI package.  This keeps Xcode previews
        // for individual Ventus views from JIT-linking Analytics,
        // Crashlytics, and all of their transitive dependencies.
        .library(
            name: "VentusFirebase",
            targets: ["VentusFirebase"]),
    ],
    dependencies: [
        .package(url: "https://github.com/forescoop/ventus-core.git", branch: "dev"),
        .package(url: "https://github.com/forescoop/ventus-openmeteo.git", branch: "dev"),
        .package(url: "https://github.com/firebase/firebase-ios-sdk.git", from: "12.0.0"),
    ],
    targets: [
        .target(
            name: "VentusProviders",
            dependencies: [
                .product(name: "Ventus", package: "ventus-core"),
                .product(name: "VentusOpenMeteo", package: "ventus-openmeteo"),
            ],
            path: "Sources/VentusProviders"),
        .target(
            name: "VentusWidgets",
            dependencies: [.product(name: "Ventus", package: "ventus-core"), "VentusProviders"],
            path: "Sources/VentusWidgets"),
        .target(
            name: "VentusFirebase",
            dependencies: [
                .product(name: "Ventus", package: "ventus-core"),
                .product(
                    name: "FirebaseAnalytics",
                    package: "firebase-ios-sdk",
                    condition: .when(platforms: [.iOS, .macOS, .tvOS])
                ),
                .product(
                    name: "FirebaseRemoteConfig",
                    package: "firebase-ios-sdk",
                    condition: .when(platforms: [.iOS, .macOS, .tvOS])
                ),
                .product(
                    name: "FirebaseCrashlytics",
                    package: "firebase-ios-sdk",
                    condition: .when(platforms: [.iOS, .macOS, .tvOS, .watchOS])
                ),
            ],
            path: "Sources/VentusFirebase"),
        .testTarget(
            name: "VentusAppTests",
            dependencies: ["VentusProviders", .product(name: "Ventus", package: "ventus-core")],
            path: "Tests/VentusAppTests"),
    ]
)
