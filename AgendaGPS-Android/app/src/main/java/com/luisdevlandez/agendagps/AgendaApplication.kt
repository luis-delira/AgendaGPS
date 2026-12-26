package com.luisdevlandez.agendagps

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.luisdevlandez.agendagps.util.LocalPhotos
import com.luisdevlandez.agendagps.util.Reminders

class AgendaApplication : Application() {
    val photos by lazy { LocalPhotos(this) }

    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
        Reminders.restoreAll(this)
        if (BuildConfig.USE_EMULATORS) {
            // 10.0.2.2 es el Mac visto desde el emulador de Android
            FirebaseAuth.getInstance().useEmulator("10.0.2.2", 9099)
            FirebaseFirestore.getInstance().useEmulator("10.0.2.2", 8792)
        }
    }
}
