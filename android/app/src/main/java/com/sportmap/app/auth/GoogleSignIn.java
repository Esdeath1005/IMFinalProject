package com.sportmap.app.auth;

import android.app.Activity;
import android.os.CancellationSignal;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.sportmap.app.R;

/**
 * 跳出 Google 帳號選擇，拿到 ID Token 交給後端驗證（Credential Manager）。
 * Shows the Google account picker and returns an ID token for the backend to verify (Credential Manager).
 *
 * 設定：res/values/google_sign_in.xml 的 google_web_client_id 填 Google Cloud「網頁應用程式」用戶端 ID，
 * 和後端的 GOOGLE_CLIENT_ID 相同。另外要建一個 Android 用戶端（套件名稱＋每台電腦的 SHA-1）。
 * Setup: put the "Web application" client ID (same as the backend's GOOGLE_CLIENT_ID) in
 * google_web_client_id, and create an Android client with the package name and each laptop's SHA-1.
 */
public final class GoogleSignIn {

    /** 拿到 ID Token / Got an ID token */
    public interface OnToken {
        void onToken(String idToken);
    }

    private GoogleSignIn() {
    }

    public static boolean isConfigured(Activity activity) {
        return !activity.getString(R.string.google_web_client_id).isEmpty();
    }

    public static void start(Activity activity, OnToken onToken) {
        String clientId = activity.getString(R.string.google_web_client_id);
        if (clientId.isEmpty()) {
            Toast.makeText(activity, "還沒設定 Google 登入（google_web_client_id）", Toast.LENGTH_LONG).show();
            return;
        }
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder().addCredentialOption(option).build();
        CredentialManager.create(activity).getCredentialAsync(activity, request, new CancellationSignal(),
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        Credential credential = result.getCredential();
                        if (credential instanceof CustomCredential
                                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            onToken.onToken(GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken());
                        } else {
                            Toast.makeText(activity, "Google 登入失敗，請再試一次", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        if (!(e instanceof GetCredentialCancellationException)) {
                            Toast.makeText(activity, "Google 登入失敗：" + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }
}
