package io.github.patrikstar.plaza.shared.kernel

/** What Plaza accepts about a person, at sign-up and in the profile. The server checks it, the apps say it before sending. */
public object PersonRules {
    /** Of the first and of the last name; the length of the Kotlin string. */
    public const val MAX_NAME_LENGTH: Int = 50

    /** The same as for the identity check: a younger person couldn't get an account in the bank. */
    public const val MIN_AGE_YEARS: Int = 18
}
