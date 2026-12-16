package com.dogapp

import com.dogapp.viewmodel.SessionViewModel

import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isNotEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.Matchers.not
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @Test
    fun loginFieldsAndValidationFlow() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.splashAnimation)).check(matches(isDisplayed()))
            onView(withText(R.string.brand)).check(matches(isDisplayed()))
            waitUntil { onView(withId(R.id.login)).check(matches(isNotEnabled())) }
            onView(withId(R.id.register)).check(matches(isEnabled()))
            onView(withId(R.id.email)).perform(replaceText("a".repeat(45)))
            onView(withId(R.id.email)).check(matches(withText("a".repeat(40))))
            onView(withId(R.id.login)).check(matches(isNotEnabled()))
            onView(withId(R.id.register)).check(matches(isEnabled())).perform(click())
            onView(withId(R.id.registerSubmit)).check(matches(isNotEnabled()))
            pressBack()
            onView(withId(R.id.email)).perform(replaceText("vet@dogapp.com"))
            onView(withId(R.id.password)).perform(replaceText("12345678"), closeSoftKeyboard())
            onView(withId(R.id.password)).check(matches(withText("123456")))
            onView(withId(R.id.login)).check(matches(isEnabled()))
            onView(withId(R.id.register)).check(matches(isEnabled()))

            scenario.onActivity { activity ->
                ViewModelProvider(activity)[SessionViewModel::class.java].authenticated = true
                (activity.supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment)
                    .navController
                    .navigate(R.id.login_to_home)
            }
            onView(withId(R.id.add)).check(matches(isDisplayed())).perform(click())
            onView(withId(R.id.save)).check(matches(isNotEnabled()))
            onView(withId(R.id.name)).perform(replaceText("Nala"))
            onView(withId(R.id.breed)).perform(replaceText("Akita"))
            onView(withId(R.id.owner)).perform(replaceText("Ana Torres"))
            onView(withId(R.id.phone)).perform(replaceText("3001234567"), closeSoftKeyboard())
            onView(withId(R.id.save)).perform(scrollTo(), click())
            onView(withText("Selecciona un síntoma")).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.add)).check(matches(isDisplayed()))
        }
    }

    private fun waitUntil(check: () -> Unit) {
        val deadline = System.currentTimeMillis() + 8000
        var last: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            try {
                check()
                return
            } catch (e: Throwable) {
                last = e
            }
            Thread.sleep(100)
        }
        throw AssertionError("Screen did not reach expected state", last)
    }
}
