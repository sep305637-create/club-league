package com.example.data.remote

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

fun toFriendlyPersianFirestoreMessage(error: Throwable): String {
  val fsEx = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
  val msg = fsEx?.message ?: error.message.orEmpty()
  return when (fsEx?.code) {
    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
      "دسترسی به این عملیات توسط قوانین امنیتی سرور مجاز نیست."
    FirebaseFirestoreException.Code.UNAVAILABLE ->
      "اتصال به سرور ابری برقرار نشد. وضعیت اینترنت خود را بررسی کنید."
    FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
      "سقف درخواست روزانه سرور تکمیل شده است. لطفاً بعداً دوباره تلاش کنید."
    FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
      msg.ifBlank { "پیش‌شرط انجام عملیات برقرار نیست." }
    else -> msg.ifBlank { "خطا در ارتباط با سرور بازی رخ داد." }
  }
}
