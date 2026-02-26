package io.ktor.samples.kodein

import io.ktor.resources.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.html.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.defaultheaders.*
import io.ktor.server.resources.*
import io.ktor.server.routing.*
import kotlinx.html.*
import org.kodein.di.*
import org.kodein.type.jvmType

/**
 * Application entry point.
 *
 * Starts an embedded Netty server on port 8080
 * and bootstraps the application using DI.
 */
fun main() {
    embeddedServer(Netty, port = 8080) {
        kodeinApplication { application ->
            advancedApplication(application)
        }
    }.start(wait = true)
}

internal fun DI.MainBuilder.advancedApplication(application: Application) {
    application.install(DefaultHeaders)

    bind<Users.IRepository>() with singleton { Users.Repository() }
    bind<Users.Controller>() with singleton { Users.Controller(di) }
}

object Users {

    class Controller(override val di: DI) : KodeinController() {

        private val repository: IRepository by instance()

        override fun Routing.registerRoutes() {

            // Root route using typed resources
            get<Routes.Root> {
                call.respondHtml {
                    body {
                        h2 { +"Kodein DI Sample" }
                        p {
                            +"Visit "
                            a(application.href(Routes.Users)) { +" /users " }
                            +"to see the user list."
                        }
                    }
                }
            }

            get<Routes.Users> {
                call.respondHtml {
                    body {
                        ul {
                            for (user in repository.list()) {
                                li {
                                    a(application.href(Routes.User(user.name))) {
                                        +user.name
                                    }
                                }
                            }
                        }
                    }
                }
            }

            get<Routes.User> { resource ->
                call.respondHtml {
                    body {
                        h1 { +resource.name }
                    }
                }
            }
        }
    }

    data class User(val name: String)

    interface IRepository {
        fun list(): List<User>
    }

    class Repository : IRepository {
        private val initialUsers = listOf(User("test"), User("demo"))
        private val usersByName = initialUsers.associateBy { it.name }

        override fun list() = usersByName.values.toList()
    }

    object Routes {

        @Resource("/")
        object Root

        @Resource("/users")
        object Users

        @Resource("/users/{name}")
        data class User(val name: String)
    }
}

/**
 * Bootstraps DI and automatically registers all KodeinController subclasses.
 */
fun Application.kodeinApplication(
    kodeinMapper: DI.MainBuilder.(Application) -> Unit = {}
) {
    val application = this

    application.install(Resources)

    val kodein = DI {
        bind<Application>() with instance(application)
        kodeinMapper(this, application)
    }

    routing {

        fun findControllers(kodein: DI): List<KodeinController> =
            kodein.container.tree.bindings.keys
                .filter { bind ->
                    val clazz = bind.type.jvmType as? Class<*> ?: return@filter false
                    KodeinController::class.java.isAssignableFrom(clazz)
                }
                .map { bind ->
                    val result by kodein.Instance(bind.type)
                    result as KodeinController
                }

        findControllers(kodein).forEach { controller ->
            controller.apply { registerRoutes() }
        }
    }
}

abstract class KodeinController : DIAware {
    abstract fun Routing.registerRoutes()
}