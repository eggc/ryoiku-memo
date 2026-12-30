package net.eggc.ryoikumemo.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class User(
    val id: String,
    val isAnonymous: Boolean,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
)

interface AuthRepository {
    val currentUser: StateFlow<User?>
    fun signOut()
}

class FirebaseAuthRepository(private val auth: FirebaseAuth) : AuthRepository {
    private val _currentUser = MutableStateFlow(auth.currentUser?.toUser())
    override val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    init {
        // 匿名アカウントに Google を連携しても uid は変わらず AuthStateListener は呼ばれないので、トークンの変化を見る
        auth.addIdTokenListener(FirebaseAuth.IdTokenListener { _currentUser.value = it.currentUser?.toUser() })
    }

    override fun signOut() = auth.signOut()

    private fun FirebaseUser.toUser() = User(
        id = uid,
        isAnonymous = isAnonymous,
        displayName = displayName,
        email = email,
        photoUrl = photoUrl?.toString(),
    )
}
