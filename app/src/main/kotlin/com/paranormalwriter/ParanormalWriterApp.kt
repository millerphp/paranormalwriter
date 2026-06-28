package com.paranormalwriter

import android.app.Application
import com.paranormalwriter.di.AppContainer
import com.paranormalwriter.feature.session.SessionCoordinator
import com.paranormalwriter.feature.session.SessionServiceHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point that owns the [AppContainer] composition root (ADR 013).
 * Android entry points obtain their dependencies from here.
 *
 * The application-scoped [CoroutineScope] hosts the shared microphone capture
 * (ADR 008) and the live Session loop; it lives for the process lifetime in this
 * build. Implements [SessionServiceHost] so the foreground `SessionService`
 * obtains its coordinator + scope without referencing concrete wiring (ADR 007).
 *
 * On startup it begins collecting live signals and runs F-001 crash/OS-kill
 * recovery off the main thread (finalizing any Session a previous killed process
 * left un-ended at its last activity).
 */
class ParanormalWriterApp : Application(), SessionServiceHost {

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob())

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope)
        // Begin collecting live signals so the Stroke Selector samples them (ADR 002).
        container.startSignals(appScope)
        // F-001: finalize any orphaned Session off the main thread, before review.
        appScope.launch(Dispatchers.IO) {
            container.recoverSessions()
        }
    }

    override val sessionCoordinator: SessionCoordinator
        get() = container.sessionCoordinator

    override val sessionScope: CoroutineScope
        get() = appScope
}
