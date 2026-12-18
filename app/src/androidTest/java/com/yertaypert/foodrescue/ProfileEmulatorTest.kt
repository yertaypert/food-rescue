package com.yertaypert.foodrescue

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.yertaypert.foodrescue.data.repository.FirestoreUserProfileRepositoryImpl
import com.yertaypert.foodrescue.domain.model.AccountType
import com.yertaypert.foodrescue.domain.model.UserProfile
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test

/** Run with the demo Auth and Firestore emulators. Never creates live accounts. */
class ProfileEmulatorTest {
    companion object {
        @BeforeClass @JvmStatic fun requireEmulators() = assumeTrue(BuildConfig.USE_FIREBASE_EMULATOR)
    }

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(15000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openProfile() {
        waitFor(hasContentDescription("Notifications"))
        compose.onNodeWithContentDescription("Profile").performClick()
        waitFor(hasContentDescription("Edit profile"))
    }

    // The demo emulator accepts an admin fixture. Never use the production database.
    private fun approveDemoShop(uid: String) {
        val host = BuildConfig.FIREBASE_EMULATOR_HOST
        check(BuildConfig.USE_FIREBASE_EMULATOR && host in setOf("127.0.0.1", "10.0.2.2"))
        val endpoint = "http://$host:8080/v1/projects/demo-foodrescue/databases/(default)/documents/pilotBusinesses?documentId=$uid"
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.setRequestProperty("Authorization", "Bearer owner")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.outputStream.bufferedWriter().use {
                it.write("""{"fields":{"businessName":{"stringValue":"Golden Crumb"}}}""")
            }
            assertEquals(200, connection.responseCode)
        } finally {
            connection.disconnect()
        }
    }

    private fun logout() {
        compose.onNodeWithText("Log out").performScrollTo().performClick()
        compose.onNode(hasText("Log out") and hasAnyAncestor(isDialog())).performClick()
        waitFor(hasContentDescription("Profile"))
    }

    @Test fun editRecreateSignInAndSwitchRoles() = runBlocking {
        compose.waitForIdle()
        val app = FirebaseApp.getInstance("foodrescue-emulator")
        check(app.options.projectId == "demo-foodrescue")
        val auth = FirebaseAuth.getInstance(app)
        val db = FirebaseFirestore.getInstance(app)
        val profiles = FirestoreUserProfileRepositoryImpl(db)
        val nonce = System.currentTimeMillis()
        val email = "seeker-$nonce@example.com"
        val password = "demo-$nonce"
        suspend fun register(address: String, name: String, role: AccountType): String {
            val user = auth.createUserWithEmailAndPassword(address, password).await().user!!
            assertTrue(profiles.saveProfile(UserProfile(user.uid, address, name, role,
                if (role == AccountType.BUSINESS) "Bakery" else null, "Abay 12")))
            return user.uid
        }
        try {
            withTimeout(90000) {
                auth.signOut()
                waitFor(hasContentDescription("Profile"))
                compose.onNodeWithContentDescription("Profile").performClick()
                waitFor(hasText("Log in"))
                compose.onNodeWithContentDescription("Back").performClick()
                val uid = register(email, "Aida", AccountType.USER)
                openProfile()
                compose.onNodeWithText("Notifications").performClick()
                waitFor(hasText("You're all caught up"))
                compose.onNodeWithContentDescription("Back").performClick()
                compose.onNodeWithText("My pickups").performClick()
                waitFor(hasText("No pickups yet"))
                compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                waitFor(hasText("My addresses"))
                compose.onNodeWithText("My addresses").performClick()
                compose.onNodeWithText("Add address").assertExists()
                compose.onNodeWithContentDescription("Close saved addresses").performClick()
                compose.onNodeWithContentDescription("Edit profile").performClick()
                waitFor(hasSetTextAction())
                compose.onNode(hasSetTextAction()).performTextReplacement("Aida Karim")
                compose.onNodeWithText("Save changes").performScrollTo().performClick()
                waitFor(hasContentDescription("Edit profile"))
                assertEquals("Aida Karim", db.document("users/$uid").get(Source.SERVER).await().getString("displayName"))
                compose.activityRule.scenario.recreate()
                waitFor(hasText("Aida Karim"))
                compose.onNodeWithText("Settings").performScrollTo().performClick()
                compose.onNodeWithText("Reset password").performClick()
                compose.onNodeWithText("Send link").performClick()
                waitFor(hasText("Check $email for a password reset link."))
                compose.onNodeWithContentDescription("Back").performClick()
                logout()
                assertNull(auth.currentUser)
                auth.signInWithEmailAndPassword(email, password).await()
                assertEquals("Aida Karim", auth.currentUser?.displayName)
                openProfile()
                compose.onNodeWithText("Aida Karim").assertExists()
                logout()
                val shop = register("shop-$nonce@example.com", "Golden Crumb", AccountType.BUSINESS)
                openProfile()
                waitFor(hasText("Bakery · Pending approval"))
                compose.onNodeWithText("Aida Karim").assertDoesNotExist()
                compose.onNodeWithText("Pickup addresses").assertDoesNotExist()
                compose.onNodeWithContentDescription("Edit profile").performClick()
                compose.onNodeWithText("Bakery").performClick()
                compose.onNodeWithText("Café").performClick()
                compose.onNodeWithText("Abay 12").performTextReplacement("Abay 15")
                compose.onNodeWithText("Save changes").performScrollTo().performClick()
                waitFor(hasText("Café · Pending approval"))
                val record = db.document("users/$shop").get(Source.SERVER).await()
                assertEquals("Abay 15", record.getString("address"))
                assertEquals("Golden Crumb", record.getString("displayName"))
                assertEquals("business", record.getString("accountType"))
                approveDemoShop(shop)
                waitFor(hasText("Café · Approved"))
                compose.onNodeWithText("Pickup addresses").performScrollTo().performClick()
                waitFor(hasText("Add pickup address"))
                compose.onNodeWithContentDescription("Close pickup addresses").performClick()
                compose.onNodeWithText("My listings").performClick()
                waitFor(hasText("New listing"))
            }
        } finally {
            auth.signOut()
        }
    }
}
