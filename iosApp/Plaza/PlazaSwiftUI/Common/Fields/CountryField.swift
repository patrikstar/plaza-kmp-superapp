import PlazaDesignSystem
import Shared
import SwiftUI

/// The countries Plaza serves (ADR-044) with their names in the language of the app, which iOS knows itself.
struct CountryOption: Identifiable {
    /// ISO 3166-1 alpha-2.
    let code: String
    var id: String { code }

    var name: String {
        Locale.current.localizedString(forRegionCode: code) ?? code
    }

    /// A flag emoji is the two letters of the code, written with "regional indicator" characters.
    var flag: String {
        String(String.UnicodeScalarView(code.unicodeScalars.compactMap { UnicodeScalar(0x1F1E6 + $0.value - 65) }))
    }

    static var all: [CountryOption] {
        Kernel.shared.countryCodes
            .map(CountryOption.init)
            .sorted { $0.name.localizedStandardCompare($1.name) == .orderedAscending }
    }
}

/// A form row that opens the list of countries in a sheet. Not a `Picker(.navigationLink)`: it pushes a screen the shared
/// back stack doesn't know.
struct CountryField: View {
    let title: LocalizedStringKey
    let countryCode: String?
    let onSelect: (String) -> Void

    @State private var isPicking = false

    var body: some View {
        Button { isPicking = true } label: {
            LabeledContent {
                HStack(spacing: PlazaSpacing.xs) {
                    if let countryCode {
                        Text(verbatim: CountryOption(code: countryCode).name)
                    }
                    DisclosureChevron()
                }
            } label: {
                Text(title).foregroundStyle(Color.plazaTextPrimary)
            }
        }
        .sheet(isPresented: $isPicking) {
            NavigationStack {
                CountryList(selectedCode: countryCode) { code in
                    onSelect(code)
                    isPicking = false
                }
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { isPicking = false }
                    }
                }
            }
        }
    }
}

/// Searchable, and it opens with the selected country in sight.
struct CountryList: View {
    let selectedCode: String?
    let onSelect: (String) -> Void

    @State private var query = ""
    private let countries = CountryOption.all

    private var found: [CountryOption] {
        query.isEmpty ? countries : countries.filter { $0.name.localizedStandardContains(query) }
    }

    var body: some View {
        ScrollViewReader { proxy in
            List(found) { country in
                Button { onSelect(country.code) } label: {
                    HStack(spacing: PlazaSpacing.sm) {
                        Text(verbatim: country.flag).accessibilityHidden(true)
                        Text(verbatim: country.name).foregroundStyle(Color.plazaTextPrimary)
                        Spacer()
                        if country.code == selectedCode {
                            Image(systemName: "checkmark").foregroundStyle(Color.plazaBrandPrimary)
                        }
                    }
                }
                .accessibilityAddTraits(country.code == selectedCode ? .isSelected : [])
                .plazaRowBackground()
            }
            .plazaListStyle()
            .background(Color.plazaBgCanvas.ignoresSafeArea())
            .overlay {
                if found.isEmpty { ContentUnavailableView.search(text: query) }
            }
            .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .always))
            .onAppear {
                if let selectedCode { proxy.scrollTo(selectedCode, anchor: .center) }
            }
        }
    }
}
