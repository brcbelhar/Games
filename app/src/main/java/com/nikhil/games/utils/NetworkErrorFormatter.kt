package com.nikhil.games.utils

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object NetworkErrorFormatter {
    fun format(throwable: Throwable?): String {
        if (throwable == null) return "An unknown error occurred."

        val message = throwable.message ?: throwable.localizedMessage ?: ""
        val lowerMessage = message.lowercase()

        return when {
            (throwable is UnknownHostException) ||
                    lowerMessage.contains("unable to resolve host") ||
                    lowerMessage.contains("no address associated with hostname") ||
                    lowerMessage.contains("unknownhostexception") -> {
                "Unable to connect to server. Please check your internet connection."
            }
            (throwable is SocketTimeoutException) || lowerMessage.contains("timeout") -> {
                "Connection timed out. Please check your internet connection and try again."
            }
            (throwable is ConnectException) || lowerMessage.contains("failed to connect") -> {
                "Failed to connect to update server. Please try again later."
            }
            throwable is IOException -> {
                "Network error occurred. Please check your connection."
            }
            message.isNotBlank() -> message
            else -> "An error occurred while connecting to update service."
        }
    }
}

fun Throwable.toUserFriendlyErrorMessage(): String = NetworkErrorFormatter.format(this)
