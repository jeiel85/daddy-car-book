package com.jeiel85.daddycarbook.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jeiel85.daddycarbook.data.EntryKind
import com.jeiel85.daddycarbook.domain.Book
import com.jeiel85.daddycarbook.domain.Days
import com.jeiel85.daddycarbook.ui.components.AppIcons
import com.jeiel85.daddycarbook.ui.components.Confirm
import com.jeiel85.daddycarbook.ui.theme.LocalInk
import com.jeiel85.daddycarbook.viewmodel.LedgerViewModel
import com.jeiel85.daddycarbook.viewmodel.Request
import kotlinx.coroutines.flow.collectLatest

private val TABLE_TYPES = arrayOf(
    "text/csv", "text/comma-separated-values", "text/plain", "application/csv", "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream",
)

private const val CAR_EDIT = "car/edit?id={id}"

@Composable
fun AppScreen(vm: LedgerViewModel) {
    val loaded by vm.book.collectAsStateWithLifecycle()
    val book = loaded ?: return
    val settings by vm.settings.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val restore by vm.restoreRequest.collectAsStateWithLifecycle()
    val canUndoRestore by vm.canUndoRestore.collectAsStateWithLifecycle()
    val request by vm.request.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val go = remember(nav) { Navigator(nav) }
    val snackbar = remember { SnackbarHostState() }
    val car = book.car(settings.carId)
    var reportCar by rememberSaveable { mutableLongStateOf(0) }
    var reportCost by rememberSaveable { mutableStateOf(false) }
    var sharedText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        // 이어서 적을 때 앞 알림이 끝나기를 기다리지 않고 바로 새 것으로 바꾼다.
        vm.notices.collectLatest { notice ->
            val result = snackbar.showSnackbar(notice.text, if (notice.undo == null) null else "되돌리기", duration = if (notice.undo == null) SnackbarDuration.Short else SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::chooseBackupFile) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openBackup) }
    val openTable = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::openImport) }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val exportReport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> uri?.let { vm.exportReport(it, reportCar, reportCost) } }
    fun launch(action: () -> Unit) { runCatching(action).onFailure { vm.notify("파일을 고르는 앱이 없어요") } }
    val pickers = FilePickers(
        createBackup = { launch { createBackup.launch("차계부 백업.json") } },
        openBackup = { launch { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } },
        exportCsv = { launch { exportCsv.launch("차계부 ${Days.today()}.csv") } },
        exportReport = { target, withCost ->
            reportCar = target.id
            reportCost = withCost
            launch { exportReport.launch("${target.name} 정비 이력.pdf") }
        },
    )
    AskNotifications(book)

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // 첫 화면이 놓인 뒤에, 그리고 차가 있을 때 옮겨 간다. 차가 없으면 차를 등록하고 돌아온 다음 이어서 연다.
    LaunchedEffect(request, car == null, route) {
        val asked = request
        if (asked == null || car == null || route == null || route == CAR_EDIT) return@LaunchedEffect
        vm.request.value = null
        when (asked) {
            is Request.Shared -> { sharedText = asked.text; go.entry(shared = true) }
            Request.Fuel -> go.entry()
            Request.Odometer -> go.entry(kind = EntryKind.ODO)
        }
    }
    val tab = Tab.entries.firstOrNull { it.route == route }
    Scaffold(
        containerColor = LocalInk.current.paper,
        // 적는 화면에서는 맨 아래 '저장' 단추를 가리지 않게 그 위에 띄운다.
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = if (tab == null) 84.dp else 0.dp)) },
        bottomBar = { if (tab != null) Tabs(tab, go::tab) },
        floatingActionButton = { if (tab == Tab.LEDGER && car != null) AddButton(go) },
    ) { padding ->
        NavHost(
            nav, Tab.LEDGER.route, Modifier.padding(padding).fillMaxSize(),
            enterTransition = { if (targetState.destination.route in TAB_ROUTES) EnterTransition.None else fadeIn() },
            exitTransition = { if (targetState.destination.route in TAB_ROUTES) ExitTransition.None else fadeOut() },
        ) {
            composable(Tab.LEDGER.route) { LedgerScreen(book, car, vm, go, pickers.openBackup) }
            composable(Tab.CARES.route) { CaresScreen(book, car, vm, go) }
            composable(Tab.STATS.route) { StatsScreen(book, car, vm, go) }
            composable(Tab.MORE.route) { MoreScreen(book, settings, vm, go, pickers, canUndoRestore) }
            composable(
                "entry?id={id}&kind={kind}&care={care}&shared={shared}",
                listOf(id("id"), id("care"), navArgument("kind") { defaultValue = EntryKind.FUEL.name }, navArgument("shared") { type = NavType.BoolType; defaultValue = false }),
            ) {
                EntryScreen(book, car, vm, go, it.id("id"), EntryKind.valueOf(it.arguments?.getString("kind") ?: EntryKind.FUEL.name), it.id("care"), if (it.arguments?.getBoolean("shared") == true) sharedText else "")
            }
            composable(CAR_EDIT, listOf(id("id"))) { CarEditScreen(book, vm, go, it.id("id")) }
            composable("care/edit?id={id}", listOf(id("id"))) { CareEditScreen(book, car, vm, go, it.id("id")) }
            composable("import") { ImportScreen(importState, car, vm, go) { launch { openTable.launch(TABLE_TYPES) } } }
        }
    }

    restore?.let { r ->
        Confirm(
            "이 백업으로 되살릴까요?",
            "${r.fileName}\n차 ${r.ledger.cars.size}대, 기록 ${r.ledger.entries.size}건, 챙길 일 ${r.ledger.cares.size}개\n\n" +
                if (book.ledger.isEmpty) "지금 장부는 비어 있어요." else "지금 장부의 기록 ${book.ledger.entries.size}건은 이 백업으로 바뀌어요. '더보기'에서 되돌릴 수 있어요.",
            "되살리기", vm::confirmRestore, vm::cancelRestore,
        )
    }
}

private val TAB_ROUTES = Tab.entries.map { it.route }

private fun id(name: String) = navArgument(name) { type = NavType.LongType; defaultValue = 0L }

private fun NavBackStackEntry.id(name: String) = arguments?.getLong(name) ?: 0L

@Composable
fun Tabs(selected: Tab, onSelect: (Tab) -> Unit) {
    val ink = LocalInk.current
    Column {
        HorizontalDivider(color = ink.line)
        NavigationBar(containerColor = ink.paper, tonalElevation = 0.dp) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    tab == selected, { onSelect(tab) },
                    icon = { Icon(when (tab) { Tab.LEDGER -> AppIcons.Ledger; Tab.CARES -> AppIcons.Wrench; Tab.STATS -> AppIcons.Chart; Tab.MORE -> AppIcons.More }, null) },
                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ink.ink, selectedTextColor = ink.ink, indicatorColor = ink.fill,
                        unselectedIconColor = ink.soft, unselectedTextColor = ink.soft,
                    ),
                )
            }
        }
    }
}

/** 가장 자주 하는 주유로 바로 연다. 다른 종류는 그 화면 맨 위에서 고른다. 이 단추는 [text]를 화면 읽기에 넘기지 않아 아이콘에 이름을 붙인다. */
@Composable
fun AddButton(go: Navigator) = ExtendedFloatingActionButton(
    text = { Text("기록하기", style = MaterialTheme.typography.labelLarge) }, icon = { Icon(AppIcons.Plus, "기록하기") },
    onClick = { go.entry() }, shape = RoundedCornerShape(12.dp), containerColor = LocalInk.current.ink, contentColor = LocalInk.current.onInk,
)

/** 알릴 일이 처음 생겼을 때 한 번만 묻는다. 켜자마자 묻지 않는다. */
@Composable
private fun AskNotifications(book: Book) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var asked by rememberSaveable { mutableStateOf(false) }
    val needed = book.ledger.cares.any { !it.isDone }
    LaunchedEffect(needed) {
        // 이미 허용했거나 두 번 거절한 기기에서는 시스템이 창을 띄우지 않고 바로 답한다.
        if (needed && !asked) { asked = true; ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}
