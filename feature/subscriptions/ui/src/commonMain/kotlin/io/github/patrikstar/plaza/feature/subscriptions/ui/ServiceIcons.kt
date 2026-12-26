package io.github.patrikstar.plaza.feature.subscriptions.ui

import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.Res
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_1password
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_audible
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_bitwarden
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_coursera
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_crunchyroll
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_duolingo
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_evernote
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_figma
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_glovo
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_google_gemini
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_grammarly
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_hbo_max
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_headspace
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_jetbrains
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_netflix
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_nordvpn
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_notion
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_patreon
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_perplexity
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_playstation_plus
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_proton
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_soundcloud
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_spotify
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_strava
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_telegram_premium
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_tinder
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_todoist
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_twitch
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_vodafone
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_x_premium
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_youtube_music
import io.github.patrikstar.plaza.feature.subscriptions.ui.resources.service_youtube_premium
import org.jetbrains.compose.resources.DrawableResource

/** By the service's id in the catalogue. A service without one is drawn as a letter; `ICONS.md` says why and lists the sources. */
internal val serviceIcons: Map<String, DrawableResource> = mapOf(
    "1password" to Res.drawable.service_1password,
    "audible" to Res.drawable.service_audible,
    "bitwarden" to Res.drawable.service_bitwarden,
    "coursera" to Res.drawable.service_coursera,
    "crunchyroll" to Res.drawable.service_crunchyroll,
    "duolingo" to Res.drawable.service_duolingo,
    "evernote" to Res.drawable.service_evernote,
    "figma" to Res.drawable.service_figma,
    "glovo" to Res.drawable.service_glovo,
    "google-gemini" to Res.drawable.service_google_gemini,
    "grammarly" to Res.drawable.service_grammarly,
    "hbo-max" to Res.drawable.service_hbo_max,
    "headspace" to Res.drawable.service_headspace,
    "jetbrains" to Res.drawable.service_jetbrains,
    "netflix" to Res.drawable.service_netflix,
    "nordvpn" to Res.drawable.service_nordvpn,
    "notion" to Res.drawable.service_notion,
    "patreon" to Res.drawable.service_patreon,
    "perplexity" to Res.drawable.service_perplexity,
    "playstation-plus" to Res.drawable.service_playstation_plus,
    "proton" to Res.drawable.service_proton,
    "soundcloud" to Res.drawable.service_soundcloud,
    "spotify" to Res.drawable.service_spotify,
    "strava" to Res.drawable.service_strava,
    "telegram-premium" to Res.drawable.service_telegram_premium,
    "tinder" to Res.drawable.service_tinder,
    "todoist" to Res.drawable.service_todoist,
    "twitch" to Res.drawable.service_twitch,
    "vodafone" to Res.drawable.service_vodafone,
    "x-premium" to Res.drawable.service_x_premium,
    "youtube-music" to Res.drawable.service_youtube_music,
    "youtube-premium" to Res.drawable.service_youtube_premium,
)
