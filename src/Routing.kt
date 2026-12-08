package org.jetbrains.amper.ktor

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.html.respondHtml
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.swagger.swaggerUI
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.util.getValue
import kotlinx.html.*
import kotlinx.serialization.Serializable
import org.intellij.lang.annotations.Language
import kotlin.uuid.Uuid

@Language("CSS")
val styleSheet = """
    * { font-family: sans-serif; }
    li { cursor: pointer; }
    .done { 
      text-decoration: line-through;
      color: gray;
    }
""".trimIndent()

@Language("JavaScript")
fun toggleScript(id: Uuid) = """
    const li = this;
    const completed = !li.classList.contains('done');
    fetch('/api/items/$id', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ id: '$id', text: li.textContent, completed: completed })
    }).then(response => {
        if (response.ok) li.classList.toggle('done', completed);
    });
""".trimIndent()

fun Application.configureRouting() {
    @Serializable
    data class ShoppingItem(
        val id: Uuid,
        val text: String,
        val completed: Boolean = false,
    )

    val shoppingList = mutableListOf(
        ShoppingItem(Uuid.random(), "Scarf", completed = true),
        ShoppingItem(Uuid.random(), "Toy car"),
        ShoppingItem(Uuid.random(), "Toboggan"),
        ShoppingItem(Uuid.random(), "Doll"),
    )

    routing {
        /**
         * Shopping list HTML page.
         */
        get {
            call.respondHtml {
                head {
                    title { +"Shopping List" }
                    style { +styleSheet }
                }
                body {
                    h1 { +"Shopping List" }
                    ul {
                        for ((id, text, completed) in shoppingList) {
                            li(if (completed) "done" else "") {
                                onClick = toggleScript(id)
                                +text
                            }
                        }
                    }
                    br()

                    a(href = "/swagger") {
                        +"Swagger Docs"
                    }
                }
            }
        }

        /**
         * Interactive API documentation.
         */
        swaggerUI("/swagger")

        /**
         * REST API.
         */
        route("/api") {
            install(ContentNegotiation) {
                json()
            }
            route("/items") {
                /**
                 * Get a list of shopping items.
                 */
                get {
                    call.respond(shoppingList)
                }
                /**
                 * Create a new item.
                 */
                post {
                    val newItem: ShoppingItem = call.receive()
                    shoppingList.add(newItem)
                    call.respond(HttpStatusCode.Created)
                }
                route("/{id}") {
                    /**
                     * Update a shopping item.
                     */
                    put {
                        val id: Uuid by call.parameters
                        val updatedItem: ShoppingItem = call.receive()
                        val index = shoppingList.indexOfFirst { it.id == id }
                        if (index == -1) {
                            call.respond(HttpStatusCode.NotFound)
                        } else {
                            shoppingList[index] = updatedItem
                            call.respond(HttpStatusCode.NoContent)
                        }
                    }
                    /**
                     * Delete an item.
                     */
                    delete {
                        val id: Uuid by call.parameters
                        val index = shoppingList.indexOfFirst { it.id == id }
                        if (index == -1) {
                            call.respond(HttpStatusCode.NotFound)
                        } else {
                            shoppingList.removeAt(index)
                            call.respond(HttpStatusCode.NoContent)
                        }
                    }
                }
            }
        }
    }
}