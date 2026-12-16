package com.dogapp

import com.dogapp.viewmodel.SessionViewModel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith

/** UI validation only: no Firebase sign-in and no appointment is written. */
@RunWith(AndroidJUnit4::class)
class NewAppointmentTest {
    @Test fun limitsRequiredFieldsAndRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                ViewModelProvider(activity)[SessionViewModel::class.java].authenticated = true
                val nav = (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
                nav.navigate(R.id.homeFragment)
            }
            onView(withId(R.id.add)).perform(click())
            onView(withId(R.id.title)).check(matches(withText(R.string.new_title)))
            onView(withId(R.id.save)).check(matches(isNotEnabled()))
            onView(withId(R.id.name)).perform(replaceText("a".repeat(20)))
            onView(withId(R.id.name)).check(matches(withText("a".repeat(15))))
            onView(withId(R.id.name)).perform(replaceText("Luna"))
            onView(withId(R.id.breed)).perform(replaceText("Akita"))
            onView(withId(R.id.owner)).perform(scrollTo(), replaceText("b".repeat(35)))
            onView(withId(R.id.owner)).check(matches(withText("b".repeat(30))))
            onView(withId(R.id.owner)).perform(replaceText("Ana Torres"))
            onView(withId(R.id.phone)).perform(scrollTo(), replaceText("300123456789"), closeSoftKeyboard())
            onView(withId(R.id.phone)).check(matches(withText("3001234567")))
            onView(withId(R.id.save)).check(matches(isEnabled()))
            scenario.recreate()
            onView(withId(R.id.name)).check(matches(withText("Luna")))
            onView(withId(R.id.breed)).check(matches(withText("Akita")))
            onView(withId(R.id.owner)).check(matches(withText("Ana Torres")))
            onView(withId(R.id.phone)).check(matches(withText("3001234567")))
            onView(withId(R.id.save)).perform(scrollTo(), click())
            onView(withText("Selecciona un síntoma")).check(matches(isDisplayed()))
            onView(withId(R.id.name)).perform(scrollTo())
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val capture = instrumentation.uiAutomation.takeScreenshot()
            if (capture != null) {
                File(instrumentation.targetContext.getExternalFilesDir(null), "mp2-nueva-cita.png")
                    .outputStream().use { capture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                capture.recycle()
            }
            onView(withId(R.id.back)).perform(click())
            onView(withId(R.id.add)).check(matches(isDisplayed()))
        }
    }
}
