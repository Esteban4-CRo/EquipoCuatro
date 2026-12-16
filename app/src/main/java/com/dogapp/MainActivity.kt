package com.dogapp

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.dogapp.viewmodel.SessionViewModel
import androidx.navigation.fragment.NavHostFragment
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity(R.layout.activity_main) {
    private val session: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Survives rotation, but resets to splash/login on cold process restart.
        if (savedInstanceState != null && !session.authenticated) {
            val navController =
                (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment)
                    .navController
            val currentId = navController.currentDestination?.id
            if (currentId != null &&
                currentId != R.id.splashFragment &&
                currentId != R.id.loginFragment &&
                currentId != R.id.registerFragment
            ) {
                navController.setGraph(R.navigation.nav_graph)
            }
        }
        val root = findViewById<android.view.View>(R.id.nav_host)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe =
                insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
                )
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
    }
}
