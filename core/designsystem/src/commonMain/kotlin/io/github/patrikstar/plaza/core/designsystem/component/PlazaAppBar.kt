package io.github.patrikstar.plaza.core.designsystem.component

/** What stands at the top of a [PlazaScreenScaffold] (ADR-017 Amendment 5). A mini-app uses one kind on all its screens. */
public sealed interface PlazaAppBar {
    /** The title at the start, plain icons. */
    public data object Compact : PlazaAppBar

    /** A smaller title in the middle and round buttons; the content fades out under it. */
    public data object Centered : PlazaAppBar

    /**
     * For the main screen: whose app this is instead of a title. The scaffold's title is the name to address the person
     * by. A tap anywhere on it calls [onClick]; screen readers say [onClickLabel] ("open settings").
     *
     * @property fullName for the avatar; `null` while it isn't known.
     */
    public data class Personal(
        val fullName: String?,
        val greeting: String,
        val onClickLabel: String,
        val onClick: () -> Unit,
    ) : PlazaAppBar
}
