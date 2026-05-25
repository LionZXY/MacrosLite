package uk.kulikov.macroslite.server

import at.favre.lib.crypto.bcrypt.BCrypt
import io.ktor.server.application.*
import io.ktor.server.auth.*
import uk.kulikov.macroslite.server.db.ServerDatabase

object Passwords {
    fun hash(plain: String): String =
        BCrypt.withDefaults().hashToString(10, plain.toCharArray())
    fun verify(plain: String, hashed: String): Boolean =
        BCrypt.verifyer().verify(plain.toCharArray(), hashed).verified
}

data class UserPrincipal(val userId: String) : Principal

fun Application.installAuth(db: ServerDatabase) {
    install(Authentication) {
        basic("auth-basic") {
            realm = "MacrosLite"
            validate { creds ->
                val row = db.serverQueries.selectUser(creds.name).executeAsOneOrNull() ?: return@validate null
                if (Passwords.verify(creds.password, row.password_hash)) UserPrincipal(row.user_id) else null
            }
        }
    }
}

fun bootstrapAdmin(db: ServerDatabase) {
    val user = System.getenv("MACROS_ADMIN_USER")
    val pass = System.getenv("MACROS_ADMIN_PASS")
    if (user.isNullOrBlank() || pass.isNullOrBlank()) {
        println("WARN: MACROS_ADMIN_USER/MACROS_ADMIN_PASS not set; no users will exist.")
        return
    }
    db.serverQueries.upsertUser(user, Passwords.hash(pass))
    println("INFO: provisioned user '$user'")
}
