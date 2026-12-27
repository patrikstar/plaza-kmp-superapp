import Shared

/// Loads the pages of `items` and gives every new list to `onChange` until the task is cancelled. For a screen's `.task`.
@MainActor
func observePages<Item: AnyObject>(of items: PagedItems<Item>?, onChange: (PagedItemsState<Item>) -> Void) async {
    guard let items else { return }
    // Throws only when the task is cancelled.
    async let pages: Void? = try? await skie(items).keepLoading()
    for await state in items.state {
        onChange(state)
    }
    _ = await pages
}
