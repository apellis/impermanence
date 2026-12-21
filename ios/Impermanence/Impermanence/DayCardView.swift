//
//  DayCardView.swift
//  Impermanence
//
//  Created by Alex Ellis on 8/5/23.
//

import SwiftUI

struct DayCardView: View {
    let day: Day

    @AppStorage("use24HourClock") private var use24HourClock = false

    init(day: Day) {
        self.day = day
    }

    var body: some View {
        HStack(spacing: 14) {
            Circle().fill(day.theme.mainColor).frame(width: 13, height: 13)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                Text(day.name)
                    .font(.body)
                    .foregroundColor(Paper.ink)
                    .accessibilityAddTraits(.isHeader)
                if let rangeText = timeRangeText {
                    Text(rangeText)
                        .font(.subheadline)
                        .foregroundColor(Paper.muted)
                        .accessibilityLabel(Text("\(rangeText), ^[\(day.segments.count) segment](inflect: true)"))
                }
            }
        }
        .padding(.vertical, 12)
    }

    private var timeRangeText: String? {
        let times = day.segmentStartEndTimes
        guard let first = times.first, let last = times.last else {
            return nil
        }
        let start = TimeFormatting.formattedTime(from: first.0, use24HourClock: use24HourClock)
        let end = TimeFormatting.formattedTime(from: last.1, use24HourClock: use24HourClock)
        return "\(start) – \(end)"
    }
}

struct DayCardView_Previews: PreviewProvider {
    static var day = Day.fullDay
    static var previews: some View {
        DayCardView(day: day)
            .background(Paper.background)
            .previewLayout(.fixed(width: 400, height: 60))
    }
}
