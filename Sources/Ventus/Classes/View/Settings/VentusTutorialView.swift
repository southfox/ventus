//
//  VentusTutorialView.swift
//  Ventus package
//
//  Created by Javier Fuchs on 11/13/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import SwiftUI

/// A short, repeatable introduction to Ventus. The full feature reference
/// remains available separately in Help.
public struct VentusTutorialView: View {
    @Environment(\.dismiss) private var dismiss
#if os(tvOS)
    @Namespace private var tutorialFocus
#endif

    @Binding private var automaticallyShowsTutorial: Bool
    @State private var showsGuide = false

    public init(
        automaticallyShowsTutorial: Binding<Bool>
    ) {
        _automaticallyShowsTutorial = automaticallyShowsTutorial
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    VStack(alignment: .leading, spacing: 10) {
                        Image(systemName: "wind")
                            .font(.system(size: 42, weight: .semibold))
                            .foregroundStyle(.tint)
                        Text("Welcome to Ventus".localized)
                            .font(.largeTitle.bold())
                        Text("Forecasts from leading weather models, organized for a quick decision before you head out.".localized)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .tutorialFocusable()
#if os(tvOS)
                    .prefersDefaultFocus(true, in: tutorialFocus)
#endif

                    TutorialSection(title: "Start here".localized, symbol: "1.circle.fill") {
                        TutorialRow(
                            symbol: "mappin.and.ellipse",
                            title: "Choose a location".localized,
                            detail: "Tap the location name at the top of the screen to search spots and places or pick a saved location, then tap Done. Viewing a new place doesn’t save it.".localized
                        )
                        TutorialRow(
                            symbol: "rectangle.3.group",
                            title: "Read the dashboard".localized,
                            detail: "See current conditions and the forecast at a glance, then choose an hour for more detail.".localized
                        )
                        TutorialRow(
                            symbol: "line.3.horizontal",
                            title: "Explore forecast views".localized,
                            detail: "The menu opens Dashboard, Grid, Graph, Overview, and Settings. Your location, selected hour, and units stay in sync.".localized
                        )
                    }

                    Button {
                        showsGuide = true
                    } label: {
                        Label("Open the Ventus Guide".localized, systemImage: "book")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .accessibilityHint("Illustrated chapters for every screen".localized)

                    Toggle("Don’t show this tutorial automatically again".localized, isOn: Binding(
                        get: { !automaticallyShowsTutorial },
                        set: { automaticallyShowsTutorial = !$0 }
                    ))
                    .toggleStyle(.switch)
                    .padding(.top, 4)

                    Button("Start exploring".localized) {
                        dismiss()
                    }
                    .buttonStyle(.borderedProminent)
                    .frame(maxWidth: .infinity)
                }
                .frame(maxWidth: 720, alignment: .leading)
                .padding()
            }
#if os(tvOS)
            .focusScope(tutorialFocus)
            .onExitCommand { dismiss() }
#endif
            .navigationTitle("Tutorial".localized)
            .sheet(isPresented: $showsGuide) {
                VentusGuideView()
            }
#if os(macOS)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close".localized) { dismiss() }
                        .keyboardShortcut(.cancelAction)
                }
            }
#endif
        }
    }
}

private struct TutorialSection<Content: View>: View {
    let title: String
    let symbol: String
    var isFocusable = true
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Label(title, systemImage: symbol)
                .font(.headline)
            content
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .tutorialFocusable(isFocusable)
    }
}

private extension View {
    @ViewBuilder
    func tutorialFocusable(_ isEnabled: Bool = true) -> some View {
#if os(tvOS)
        if isEnabled {
            modifier(TutorialFocusableCard())
        } else {
            self
        }
#else
        self
#endif
    }
}

#if os(tvOS)
private struct TutorialFocusableCard: ViewModifier {
    @FocusState private var isFocused: Bool

    func body(content: Content) -> some View {
        content
            .focusable()
            .focused($isFocused)
            .scaleEffect(isFocused ? 1.03 : 1)
            .shadow(color: .black.opacity(isFocused ? 0.35 : 0), radius: isFocused ? 20 : 0, y: isFocused ? 12 : 0)
            .animation(.easeOut(duration: 0.15), value: isFocused)
    }
}
#endif

private struct TutorialRow: View {
    let symbol: String
    let title: String
    let detail: String

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: symbol)
                .foregroundStyle(.tint)
                .frame(width: 22)
            VStack(alignment: .leading, spacing: 3) {
                Text(title).fontWeight(.semibold)
                Text(detail)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
    }
}

#if DEBUG
#Preview {
    VentusTutorialView(automaticallyShowsTutorial: .constant(true))
}
#endif
