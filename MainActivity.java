package com.pardhan.ultron;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.*;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
  WebView web; SpeechRecognizer sr; TextToSpeech tts; boolean ttsReady; SharedPreferences sp;

  void js(String code){ runOnUiThread(() -> web.evaluateJavascript(code, null)); }
  String q(String s){ return JSONObject.quote(s); }

  @Override protected void onCreate(Bundle b){
    super.onCreate(b);
    sp = getSharedPreferences("ultron", 0);
    web = new WebView(this); web.setBackgroundColor(Color.parseColor("#06070b")); setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setGeolocationEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    web.setWebChromeClient(new WebChromeClient(){
      @Override public void onPermissionRequest(PermissionRequest r){ r.grant(r.getResources()); }
      @Override public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c){ c.invoke(o, true, false); }
    });
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){
        String u = r.getUrl().toString();
        if (u.startsWith("file:") || u.startsWith("about:")) return false;
        try {
          Intent i = u.startsWith("intent:") ? Intent.parseUri(u, Intent.URI_INTENT_SCHEME) : new Intent(Intent.ACTION_VIEW, r.getUrl());
          startActivity(i);
        } catch (Exception e) { js("add('a'," + q("Ye app/link khul nahi paya.") + ")"); }
        return true;
      }
    });
    web.addJavascriptInterface(new Bridge(), "AndroidSpeech");
    tts = new TextToSpeech(this, st -> {
      ttsReady = st == TextToSpeech.SUCCESS;
      if (ttsReady) tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
        public void onStart(String id){ js("onNativeSpeak(1)"); }
        public void onDone(String id){ js("onNativeSpeak(0)"); }
        public void onError(String id){ js("onNativeSpeak(0)"); }
      });
    });
    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    web.loadUrl("file:///android_asset/index.html");
  }

  void listen(String lang){
    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
      js("onNativeError(" + q("Microphone permission allow karo, phir mic dabao.") + ");onNativeEnd()"); return;
    }
    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
      js("onNativeError(" + q("Is phone me speech recognition nahi hai. Play Store se 'Google' app install/update karo.") + ");onNativeEnd()"); return;
    }
    if (sr != null) sr.destroy();
    sr = SpeechRecognizer.createSpeechRecognizer(this);
    sr.setRecognitionListener(new RecognitionListener(){
      public void onReadyForSpeech(Bundle p){} public void onBeginningOfSpeech(){} public void onRmsChanged(float v){}
      public void onBufferReceived(byte[] x){} public void onEndOfSpeech(){} public void onEvent(int t, Bundle p){}
      public void onError(int e){
        if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) js("onNativeError(" + q("Kuch sunai nahi diya, dobara mic dabao.") + ")");
        else if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) js("onNativeError(" + q("Microphone permission allow karo.") + ")");
        else if (e == SpeechRecognizer.ERROR_NETWORK || e == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) js("onNativeError(" + q("Voice ke liye internet chahiye.") + ")");
        else if (e != SpeechRecognizer.ERROR_CLIENT) js("onNativeError(" + q("Voice error " + e) + ")");
        js("onNativeEnd()");
      }
      public void onPartialResults(Bundle p){ send(p); }
      public void onResults(Bundle p){ send(p); js("onNativeEnd()"); }
      void send(Bundle p){ ArrayList<String> l = p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if (l != null && !l.isEmpty()) js("onNativeResult(" + q(l.get(0)) + ")"); }
    });
    Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
    i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
    sr.startListening(i);
  }

  class Bridge {
    @JavascriptInterface public void put(String k, String v){ sp.edit().putString(k, v).apply(); }
    @JavascriptInterface public String get(String k){ return sp.getString(k, null); }
    @JavascriptInterface public void clear(){ sp.edit().clear().apply(); }
    @JavascriptInterface public void listen(String lang){ runOnUiThread(() -> MainActivity.this.listen(lang)); }
    @JavascriptInterface public void stopListen(){ runOnUiThread(() -> { if (sr != null) sr.stopListening(); }); }
    @JavascriptInterface public void stopSpeak(){ runOnUiThread(() -> { if (tts != null) tts.stop(); }); }
    @JavascriptInterface public void speak(String t, String lang, float pitch, float rate){
      runOnUiThread(() -> { if (!ttsReady) return; tts.setLanguage(Locale.forLanguageTag(lang)); tts.setPitch(pitch); tts.setSpeechRate(rate); tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u"); });
    }
  }

  @Override protected void onDestroy(){ if (sr != null) sr.destroy(); if (tts != null) tts.shutdown(); super.onDestroy(); }
}
