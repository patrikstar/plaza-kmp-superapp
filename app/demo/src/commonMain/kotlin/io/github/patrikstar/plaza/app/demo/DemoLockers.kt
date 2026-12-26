package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.marketplace.contract.LockerResponse
import io.github.patrikstar.plaza.feature.marketplace.contract.LockersResponse

/** A few of the parcel lockers in `server/delivery`, with the same ids (ADR-051). */
internal val demoLockers = listOf(
    LockerResponse("IVF01", "Ivano-Frankivsk", "Nezalezhnosti Street 40"),
    LockerResponse("KRK02", "Kraków", "Pawia 5"),
    LockerResponse("KYI01", "Kyiv", "Khreshchatyk Street 22"),
    LockerResponse("KYI04", "Kyiv", "Obolonskyi Avenue 21"),
    LockerResponse("LVI01", "Lviv", "Svobody Avenue 28"),
    LockerResponse("LVI03", "Lviv", "Naukova Street 35"),
    LockerResponse("LVI04", "Lviv", "Stryiska Street 30"),
    LockerResponse("ODE01", "Odesa", "Derybasivska Street 11"),
    LockerResponse("WAW01", "Warsaw", "Marszałkowska 104"),
    LockerResponse("WAW04", "Warsaw", "Targowa 72"),
)

internal fun findLockers(text: String): LockersResponse {
    val words = text.lowercase().split(' ', ',').filter(String::isNotEmpty)
    return LockersResponse(
        demoLockers.filter { locker ->
            words.all { "${locker.id} ${locker.city} ${locker.address}".lowercase().contains(it) }
        },
    )
}
