//
//  DashboardAccountMenu.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/01/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import SwiftUI

struct DashboardAccountMenu: View {
    let isShowingGrid: Bool
    let isShowingGraph: Bool
    let isShowingOverview: Bool
    let showsOverviewOption: Bool
    let isLoggedIn: Bool
    let onShowDashboard: () -> Void
    let onShowGrid: () -> Void
    let onShowGraph: () -> Void
    let onShowOverview: () -> Void
    let onShowSettings: () -> Void
    let onShowTutorial: () -> Void
    let onShowGuide: () -> Void
    let onShowHelp: () -> Void
    let onShowAbout: () -> Void
    let onShowAccount: () -> Void
    let onShowFavorites: () -> Void
    let onLogout: () -> Void

    var body: some View {
        Menu {
            if isShowingGrid || isShowingGraph || isShowingOverview {
                Button("Dashboard", systemImage: "rectangle.3.group", action: onShowDashboard)
            }
            if !isShowingGrid {
                Button("Grid", systemImage: "tablecells", action: onShowGrid)
            }
            if !isShowingGraph {
                Button("Graph", systemImage: "chart.xyaxis.line", action: onShowGraph)
            }
            if showsOverviewOption, !isShowingOverview {
                Button("Overview", systemImage: "square.grid.2x2", action: onShowOverview)
            }

            Divider()

            Button("Settings", systemImage: "gearshape", action: onShowSettings)
            Button("Tutorial", systemImage: "graduationcap", action: onShowTutorial)
            Button("Ventus Guide", systemImage: "book", action: onShowGuide)
            Button("Help", systemImage: "questionmark.circle", action: onShowHelp)
            Button("About", systemImage: "info.circle", action: onShowAbout)

            Divider()

            if isLoggedIn {
                Button("Profile", systemImage: "person.crop.circle", action: onShowAccount)
                Button("Favorites", systemImage: "star", action: onShowFavorites)
                Divider()
                Button("Logout", systemImage: "rectangle.portrait.and.arrow.right", role: .destructive, action: onLogout)
            } else {
                Button("Login", systemImage: "person.crop.circle", action: onShowAccount)
            }
        } label: {
            Label("Menu", systemImage: "line.3.horizontal")
                .labelStyle(.iconOnly)
        }
        .accessibilityLabel("Menu")
    }
}

#if DEBUG
#Preview("Dashboard account menu") {
    DashboardAccountMenu(
        isShowingGrid: false,
        isShowingGraph: false,
        isShowingOverview: false,
        showsOverviewOption: true,
        isLoggedIn: true,
        onShowDashboard: {},
        onShowGrid: {},
        onShowGraph: {},
        onShowOverview: {},
        onShowSettings: {},
        onShowTutorial: {},
        onShowGuide: {},
        onShowHelp: {},
        onShowAbout: {},
        onShowAccount: {},
        onShowFavorites: {},
        onLogout: {}
    )
    .padding()
}
#endif
#endif
