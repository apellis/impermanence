//
//  SegmentCardView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/5/23.
//

import SwiftUI

struct SegmentCardView: View {
    let segment: Day.Segment
    let startTime: Date
    let endTime: Date
    let bell: Bell
    let use24HourClock: Bool
    var highlighted = false

    private var startText: String {
        TimeFormatting.formattedTime(from: startTime, use24HourClock: use24HourClock)
    }

    private var timeRangeText: String {
        let end = TimeFormatting.formattedTime(from: endTime, use24HourClock: use24HourClock)
        return "\(startText) – \(end)"
    }

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 12) {
            Text(startText)
                .font(.footnote)
                .monospacedDigit()
                .foregroundColor(highlighted ? Paper.accent : Paper.muted)
                .frame(minWidth: 76, alignment: .leading)
            Text(segment.name.isEmpty ? "Untitled segment" : segment.name)
                .frame(maxWidth: .infinity, alignment: .leading)
            if highlighted {
                Text("Now").font(.footnote)
            } else {
                HStack(spacing: 4) {
                    if bell.numRings > 1 { Text("\(bell.numRings)").font(.caption) }
                    Image(systemName: "bell")
                }
            }
        }
        .padding(.vertical, 14)
        .foregroundColor(highlighted ? Paper.accent : Paper.ink)
        .fontWeight(highlighted ? .semibold : .regular)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilitySummary)
    }

    private var accessibilitySummary: String {
        let active = highlighted ? "Now. " : ""
        let segmentName = segment.name.isEmpty ? "Untitled segment" : segment.name
        return "\(active)\(segmentName). \(timeRangeText). \(bell.numRings) chimes."
    }
}

extension View {
    @ViewBuilder
    func `if`<Transform: View>(_ condition: Bool, transform: (Self) -> Transform) -> some View {
        if condition {
            transform(self)
        } else {
            self
        }
    }
}

struct SegmentCardView_Previews: PreviewProvider {
    static var segment = Day.Segment(name: "Sit", duration: TimeInterval(45 * 60))
    static var bell = Bell.singleBell
    static var previews: some View {
        SegmentCardView(segment: segment, startTime: Date(), endTime: Date().addingTimeInterval(segment.duration), bell: bell, use24HourClock: false)
            .previewLayout(.fixed(width: 400, height: 60))
    }
}
