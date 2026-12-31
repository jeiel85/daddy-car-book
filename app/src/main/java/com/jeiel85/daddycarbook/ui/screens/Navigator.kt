package com.jeiel85.daddycarbook.ui.screens

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.jeiel85.daddycarbook.data.EntryKind

enum class Tab(val route: String, val label: String) { LEDGER("ledger", "장부"), CARES("cares", "챙길 일"), STATS("stats", "통계"), MORE("more", "더보기") }

/** 화면 이동. 그림만 그리는 시험에서는 [nav]가 없다. */
class Navigator(private val nav: NavController?) {
    fun back() { nav?.popBackStack() }

    fun tab(tab: Tab) {
        nav?.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun entry(id: Long = 0, kind: EntryKind = EntryKind.FUEL, care: Long = 0, shared: Boolean = false) = to("entry?id=$id&kind=${kind.name}&care=$care&shared=$shared")
    fun car(id: Long = 0) = to("car/edit?id=$id")
    fun care(id: Long = 0) = to("care/edit?id=$id")
    fun import() = to("import")

    private fun to(route: String) { nav?.navigate(route) { launchSingleTop = true } }
}
