//
//  ThemeView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/12/23.
//

import SwiftUI
import UIKit

enum Paper {
    private static func color(_ light: UInt32, _ dark: UInt32) -> Color {
        Color(uiColor: UIColor { traits in
            let rgb = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: CGFloat(rgb >> 16) / 255,
                           green: CGFloat((rgb >> 8) & 255) / 255,
                           blue: CGFloat(rgb & 255) / 255, alpha: 1)
        })
    }

    static let background = color(0xFFFCF6, 0x201E1B)
    static let ink = color(0x302D29, 0xFAF2DF)
    static let muted = color(0x716357, 0xC1B8A9)
    static let rule = color(0xDFD9CD, 0x524B41)
    static let wash = color(0xF2E8D8, 0x383028)
    static let accent = color(0x91441F, 0xF7B288)
    static let inverse = color(0xFFF9F0, 0x23170F)
}

extension View {
    func paperScreen() -> some View {
        self.background(Paper.background.ignoresSafeArea())
            .toolbarBackground(Paper.background, for: .navigationBar)
            .navigationBarTitleDisplayMode(.inline)
            .tint(Paper.accent)
    }

    func paperLabel() -> some View {
        self.font(.caption.weight(.semibold)).textCase(.uppercase)
            .tracking(1.2).foregroundColor(Paper.muted)
            .accessibilityAddTraits(.isHeader)
    }

    func paperAction(outlined: Bool = false) -> some View {
        self.font(.body.weight(.medium))
            .foregroundColor(outlined ? Paper.ink : Paper.inverse)
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(outlined ? Paper.background : Paper.accent, in: Capsule())
            .overlay(Capsule().strokeBorder(outlined ? Paper.rule : .clear, lineWidth: 1))
            .contentShape(Capsule())
    }

    func paperFooter() -> some View {
        self.padding(.horizontal, 22).padding(.vertical, 14)
            .background(Paper.background)
    }
}

enum UIStyle {
    static let screenPadding: CGFloat = 16
    static let cardPadding: CGFloat = 14
    static let cardCorner: CGFloat = 12
    static let sectionSpacing: CGFloat = 14
    static let timelineRailWidth: CGFloat = 2
}

struct ThemeView: View {
    let theme: Theme

    var body: some View {
        Text(theme.name)
            .padding(4)
            .frame(maxWidth: .infinity)
            .background(theme.mainColor)
            .foregroundColor(theme.accentColor)
            .clipShape(RoundedRectangle(cornerRadius: 4))
    }
}

struct ThemeView_Previews: PreviewProvider {
    static var previews: some View {
        ThemeView(theme: .buttercup)
    }
}
