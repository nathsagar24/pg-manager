package com.pgmanager.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Repo
import com.pgmanager.app.data.Store
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.ui.owner.AdmissionDoneScreen
import com.pgmanager.app.ui.owner.AdmissionScreen
import com.pgmanager.app.ui.owner.BookingsScreen
import com.pgmanager.app.ui.owner.CheckoutScreen
import com.pgmanager.app.ui.owner.OwnerHome
import com.pgmanager.app.ui.owner.ResidentDetailScreen
import com.pgmanager.app.ui.owner.RoomEditScreen
import com.pgmanager.app.ui.owner.SettingsScreen
import com.pgmanager.app.ui.resident.GrievanceDetailScreen
import com.pgmanager.app.ui.resident.NewGrievanceScreen
import com.pgmanager.app.ui.resident.ResidentHome
import com.pgmanager.app.ui.seeker.BookRoomScreen
import com.pgmanager.app.ui.seeker.MyBookingsScreen
import com.pgmanager.app.ui.seeker.RoomDetailScreen
import com.pgmanager.app.ui.seeker.VacanciesScreen
import com.pgmanager.app.util.toast
import java.time.LocalDate

sealed interface Screen {
    /** Cloud start screen: Google sign-in, your PGs, where you stay, your bookings. */
    data object Home : Screen
    data object Marketplace : Screen
    data object CloudSetup : Screen
    data object Welcome : Screen
    data object Setup : Screen
    data object OwnerLogin : Screen
    data object ResidentLogin : Screen

    data object Owner : Screen
    data class ResidentDetail(val id: String) : Screen
    data class Admission(val bookingId: String? = null, val roomId: String? = null) : Screen
    data class AdmissionDone(val id: String) : Screen
    data class RoomEdit(val id: String? = null) : Screen
    data class Checkout(val residentId: String) : Screen
    data object Bookings : Screen
    data object Settings : Screen

    data class ResidentApp(val id: String) : Screen
    data class NewGrievance(val residentId: String) : Screen
    data class GrievanceDetail(val id: String, val asOwner: Boolean) : Screen

    data object Vacancies : Screen
    data class RoomDetail(val id: String) : Screen
    data class BookRoom(val roomId: String) : Screen
    data object MyBookings : Screen
}

class Nav(val start: Screen) {
    val stack = mutableStateListOf(start)
    /** Back to the first screen (sign-in home in cloud mode, role picker in local mode). */
    fun home() = reset(start)
    val current get() = stack.last()
    fun go(s: Screen) { stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun reset(s: Screen) { stack.clear(); stack.add(s) }
    /** Replace the current screen (e.g. a finished form) with another. */
    fun replace(s: Screen) { stack.removeAt(stack.lastIndex); stack.add(s) }
}

val LocalNav = staticCompositionLocalOf<Nav> { error("no nav") }
val LocalStore = staticCompositionLocalOf<Store> { error("no store") }
val LocalSession = staticCompositionLocalOf<Session> { error("no session") }

/** Holds the store the screens are working with: the on-device one, or a Firebase one for a property. */
class Session(val local: com.pgmanager.app.data.LocalStore) {
    var store by androidx.compose.runtime.mutableStateOf<Store>(local)
        private set
    fun use(s: Store) {
        val old = store
        if (old === s) return
        store = s
        if (old !== local) old.close()
    }
    fun useLocal() = use(local)
}

/** Runs a change to the data; shows the reason as a toast if it's not allowed. Returns true on success. */
fun Store.tryUpdate(ctx: Context, change: (AppData) -> AppData): Boolean = try {
    update(change); true
} catch (e: IllegalArgumentException) {
    ctx.toast(e.message ?: "Not allowed"); false
} catch (e: IllegalStateException) {
    ctx.toast(e.message ?: "Not allowed"); false
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val session = remember { Session(Repo.get(ctx)) }
    val cloud = remember { com.pgmanager.app.cloud.Cloud.available(ctx) }
    val nav = remember { Nav(if (cloud) Screen.Home else Screen.Welcome) }
    val store = session.store
    val data by store.data.collectAsStateWithLifecycle()
    val ready by store.ready.collectAsStateWithLifecycle()
    val saved = rememberSaveableStateHolder()
    val tour = remember { com.pgmanager.app.ui.tour.Tour() }
    val tourCtx = com.pgmanager.app.ui.tour.TourCtx(data, nav, session, ctx)
    // Move the guided tour on whenever the data, the screen or what the screen reports changes.
    LaunchedEffect(data, nav.current, tour.at, tour.index, tour.active) { tour.advance(tourCtx) }

    // Add any rent / late fees that have fallen due (the owner's copy is the one that's saved).
    LaunchedEffect(store, ready) {
        val owns = store === session.local || (store as? com.pgmanager.app.cloud.CloudStore)?.scope is com.pgmanager.app.cloud.Scope.Owner
        if (ready && owns && data.property != null) store.update { Ops.refreshDues(it, LocalDate.now()) }
    }
    // Demo data made by an older version used a placeholder UPI ID.
    LaunchedEffect(Unit) {
        session.local.update { d -> if (d.property?.upiId == "urbanspace@okaxis") d.copy(property = d.property.copy(upiId = com.pgmanager.app.logic.DEMO_UPI)) else d }
    }
    val err = (store as? com.pgmanager.app.cloud.CloudStore)?.error?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(err) { if (err != null) ctx.toast(err) }

    BackHandler(enabled = nav.stack.size > 1) { nav.back() }

    CompositionLocalProvider(LocalNav provides nav, LocalStore provides store, LocalSession provides session, com.pgmanager.app.ui.tour.LocalTour provides tour) {
      androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
        if (tour.active) com.pgmanager.app.ui.tour.TourBanner(tour, tourCtx, androidx.compose.ui.Modifier.statusBarsPadding())
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier.weight(1f).let { if (tour.active) it.consumeWindowInsets(WindowInsets.statusBars) else it }
        ) {
        AnimatedContent(
            targetState = nav.current,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screens",
        ) { s ->
          saved.SaveableStateProvider(s.toString()) {
            val needsData = s !is Screen.Home && s !is Screen.Marketplace && s !is Screen.CloudSetup && s !is Screen.Welcome
            if (needsData && !ready) Loading() else when (s) {
                Screen.Home -> HomeScreen()
                Screen.Marketplace -> MarketplaceScreen()
                Screen.CloudSetup -> CloudSetupScreen()
                Screen.Welcome -> WelcomeScreen(data)
                Screen.Setup -> SetupScreen(data)
                Screen.OwnerLogin -> OwnerLoginScreen(data)
                Screen.ResidentLogin -> ResidentLoginScreen(data)
                Screen.Owner -> OwnerHome(data)
                is Screen.ResidentDetail -> ResidentDetailScreen(data, s.id)
                is Screen.Admission -> AdmissionScreen(data, s.bookingId, s.roomId)
                is Screen.AdmissionDone -> AdmissionDoneScreen(data, s.id)
                is Screen.RoomEdit -> RoomEditScreen(data, s.id)
                is Screen.Checkout -> CheckoutScreen(data, s.residentId)
                Screen.Bookings -> BookingsScreen(data)
                Screen.Settings -> SettingsScreen(data)
                is Screen.ResidentApp -> ResidentHome(data, s.id)
                is Screen.NewGrievance -> NewGrievanceScreen(data, s.residentId)
                is Screen.GrievanceDetail -> GrievanceDetailScreen(data, s.id, s.asOwner)
                Screen.Vacancies -> VacanciesScreen(data)
                is Screen.RoomDetail -> RoomDetailScreen(data, s.id)
                is Screen.BookRoom -> BookRoomScreen(data, s.roomId)
                Screen.MyBookings -> MyBookingsScreen(data)
            }
          }
        }
            }
      }
    }
}

@Composable
fun Loading() {
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center,
    ) { androidx.compose.material3.CircularProgressIndicator() }
}
