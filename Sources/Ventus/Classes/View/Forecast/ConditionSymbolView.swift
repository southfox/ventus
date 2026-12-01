import SwiftUI

struct ConditionSymbolView: View {
    let symbolName: String
    var showsWindBadge = false

    var body: some View {
        Image(systemName: symbolName)
            .overlay(alignment: .bottomTrailing) {
                if showsWindBadge {
                    Image(systemName: "wind")
                        .imageScale(.small)
                        .scaleEffect(0.6, anchor: .bottomTrailing)
                        .offset(x: 5, y: 3)
                        .accessibilityHidden(true)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(showsWindBadge ? Text("Windy".localized) : Text(""))
            .accessibilityHidden(!showsWindBadge)
    }
}
