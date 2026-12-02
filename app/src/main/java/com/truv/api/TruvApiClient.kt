package com.truv.api

import androidx.lifecycle.viewModelScope
import com.github.kittinunf.fuel.httpPost
import com.truv.BridgeTokenState
import com.github.kittinunf.fuel.*
import com.github.kittinunf.fuel.core.FuelError
import com.github.kittinunf.fuel.core.ResponseDeserializable
import com.github.kittinunf.fuel.core.await
import com.github.kittinunf.fuel.core.requests.CancellableRequest
import com.github.kittinunf.fuel.coroutines.awaitObjectResult
import com.github.kittinunf.fuel.gson.responseObject
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.truv.BridgeTokenRequest
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import java.util.UUID

data class BridgeTokenResponse(
    @SerializedName("bridge_token") var bridgeToken: String,
) {

    class Deserializer : ResponseDeserializable<BridgeTokenResponse> {
        override fun deserialize(content: String): BridgeTokenResponse =
            Gson().fromJson(content, BridgeTokenResponse::class.java)
    }
}

data class CreateUserResponse(
    @SerializedName("id") var id: String,
) {

    class Deserializer : ResponseDeserializable<CreateUserResponse> {
        override fun deserialize(content: String): CreateUserResponse =
            Gson().fromJson(content, CreateUserResponse::class.java)
    }
}

// WARNING: demo only. Never put Truv API keys (client ID, access secret) in a mobile app
// or ask users to enter them: anyone can extract them from the app and use your account.
// Keep the keys on your backend: it creates users and bridge tokens, the app only gets a bridge token.
class TruvApiClient(
    private val baseUrl: String,
    private val clientId: String,
    private val clientSecret: String,
    private val log: (String) -> Unit,
) {

    fun createUser(
        onSuccess: (id: String) -> Unit, onFailure: (statusCode: Int, body: String) -> Unit
    ) = runBlocking {
        val gson = Gson()
        val url = "$baseUrl/v1/users/"
        val body = gson.toJson(mapOf(
            "external_user_id" to "demo-app-${UUID.randomUUID()}",
            "first_name" to "John",
            "last_name" to "Doe",
        ))
        logRequestStart(url, body)
        url.httpPost().header(
            mapOf(
                "Content-Type" to "application/json",
                "X-Access-Client-Id" to clientId,
                "X-Access-Secret" to clientSecret
            )
        ).body(body)
            .awaitObjectResult(CreateUserResponse.Deserializer())
            .fold(
                { response -> onSuccess(response.id) },
                { error -> onFailure(error.response.statusCode, errorBody(error)) },
            )
    }

    fun createBridgeToken(
        userId: String,
        request: BridgeTokenRequest,
        onSuccess: (token: String) -> Unit,
        onFailure: (statusCode: Int, body: String) -> Unit
    ) = runBlocking {
        val gson = Gson()
        val url = "$baseUrl/v1/users/$userId/tokens/"
        val body = gson.toJson(request)
        logRequestStart(url, body)
        url.httpPost().header(
            mapOf(
                "Content-Type" to "application/json",
                "X-Access-Client-Id" to clientId,
                "X-Access-Secret" to clientSecret
            )
        ).body(body).awaitObjectResult(BridgeTokenResponse.Deserializer()).fold(
            { response -> onSuccess(response.bridgeToken) },
            { error -> onFailure(error.response.statusCode, errorBody(error)) },
        )

    }

    private fun errorBody(error: FuelError): String =
        if (error.response.data.isNotEmpty()) String(error.response.data) else error.message.orEmpty()

    private fun logRequestStart(url: String, body: String) {
        log("Starting request $url with clientId ${formatCredential(clientId)} and secret ${formatCredential(clientSecret)}, body: $body")
    }

    private fun formatCredential(value: String): String {
        val dashIndex = value.indexOf('-')
        val visible = if (dashIndex >= 0) value.take(dashIndex + 5) else value.take(4)
        return "\"$visible***\""
    }
}