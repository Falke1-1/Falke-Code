package com.example.subq_code.data

/**
 * Мост ошибок JS в окно живого предпросмотра: перехватывает `window.onerror`,
 * `unhandledrejection` и ошибки загрузки ресурсов, передаёт текст в Android через
 * `window.FalkePreview.reportError(message)`.
 */
object PreviewErrorBridge {
    const val JS_INTERFACE_NAME = "FalkePreview"
    const val MARKER_ATTRIBUTE = "data-falke-bridge"

    val SCRIPT: String = """<script data-falke-bridge="1">
(function(){
  if (window.__falkeBridgeInstalled) return;
  window.__falkeBridgeInstalled = true;
  var last = '';
  var lastAt = 0;
  function send(msg){
    try {
      msg = String(msg == null ? 'Unknown error' : msg);
      var now = Date.now();
      if (msg === last && now - lastAt < 1500) return;
      last = msg;
      lastAt = now;
      if (window.FalkePreview && typeof window.FalkePreview.reportError === 'function') {
        window.FalkePreview.reportError(msg);
      }
    } catch (e) {}
  }
  function describe(err){
    if (!err) return '';
    if (typeof err === 'string') return err;
    return err.stack || err.message || String(err);
  }
  window.addEventListener('error', function(e){
    if (e && e.target && e.target !== window && (e.target.src || e.target.href)) {
      send('Ошибка загрузки ресурса: ' + (e.target.src || e.target.href));
    }
  }, true);
  window.onerror = function(message, source, lineno, colno, error){
    var stack = error ? ('\n' + describe(error)) : '';
    send('window.onerror: ' + message + ' @ ' + (source || '') + ':' + (lineno || 0) + ':' + (colno || 0) + stack);
    return false;
  };
  window.addEventListener('unhandledrejection', function(e){
    var reason = e ? e.reason : null;
    send('unhandledrejection: ' + (describe(reason) || String(reason)));
  });

  // Android WebView не отрисовывает градиент, заданный прямо на html/body
  // (фон остаётся белым). Если корневой фон градиентный — дублируем его
  // фиксированным слоем под контентом: на дочернем элементе градиент работает.
  function installRootBackgroundShim(){
    try {
      if (!document.body || !document.documentElement) return;
      var shim = document.getElementById('__falke_root_background');
      var htmlStyle = getComputedStyle(document.documentElement);
      var bodyStyle = getComputedStyle(document.body);
      var source = htmlStyle;
      var image = htmlStyle.backgroundImage;
      if (!image || image === 'none') {
        source = bodyStyle;
        image = bodyStyle.backgroundImage;
      }
      if (!image || image === 'none' || image.indexOf('gradient') < 0) {
        if (shim && shim.parentNode) shim.parentNode.removeChild(shim);
        return;
      }
      if (!shim) {
        shim = document.createElement('div');
        shim.id = '__falke_root_background';
        shim.setAttribute('aria-hidden', 'true');
        shim.style.cssText = 'position:fixed!important;left:0!important;top:0!important;z-index:-2147483648!important;pointer-events:none!important;margin:0!important;padding:0!important;border:0!important;';
        document.body.insertBefore(shim, document.body.firstChild);
      }
      // В WebView 100vw/100vh на fixed-слое могут дать нулевую высоту —
      // задаём размеры явно в пикселях по реальному viewport.
      var vw = window.innerWidth || (document.documentElement ? document.documentElement.clientWidth : 0);
      var vh = window.innerHeight || (document.documentElement ? document.documentElement.clientHeight : 0);
      if (vw > 0) shim.style.setProperty('width', vw + 'px', 'important');
      if (vh > 0) shim.style.setProperty('height', vh + 'px', 'important');
      shim.style.backgroundImage = image;
      shim.style.backgroundColor = source.backgroundColor || 'transparent';
      shim.style.backgroundRepeat = source.backgroundRepeat || 'no-repeat';
      shim.style.backgroundSize = source.backgroundSize || 'cover';
      shim.style.backgroundPosition = source.backgroundPosition || 'center top';
    } catch (e) {}
  }
  function scheduleRootBackgroundShim(){
    installRootBackgroundShim();
    setTimeout(installRootBackgroundShim, 60);
    setTimeout(installRootBackgroundShim, 400);
    try {
      if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', installRootBackgroundShim, { once: true });
      }
      window.addEventListener('load', installRootBackgroundShim, { once: true });
      if (!window.__falkeShimResizeBound) {
        window.__falkeShimResizeBound = true;
        window.addEventListener('resize', function(){ setTimeout(installRootBackgroundShim, 50); });
        window.addEventListener('orientationchange', function(){ setTimeout(installRootBackgroundShim, 150); });
      }
    } catch (e) {}
  }
  scheduleRootBackgroundShim();
})();
</script>"""

    /** Вставляет перехватчик до пользовательских скриптов. */
    fun inject(html: String): String {
        if (html.contains(MARKER_ATTRIBUTE, ignoreCase = true)) return html
        val closeHead = Regex("</head\\s*>", RegexOption.IGNORE_CASE).find(html)
        if (closeHead != null) {
            return html.substring(0, closeHead.range.first) + SCRIPT + "\n" +
                html.substring(closeHead.range.first)
        }
        val openHead = Regex("<head\\b[^>]*>", RegexOption.IGNORE_CASE).find(html)
        if (openHead != null) {
            return html.substring(0, openHead.range.last + 1) + "\n" + SCRIPT +
                html.substring(openHead.range.last + 1)
        }
        val openHtml = Regex("<html\\b[^>]*>", RegexOption.IGNORE_CASE).find(html)
        if (openHtml != null) {
            return html.substring(0, openHtml.range.last + 1) + "\n<head>" + SCRIPT + "</head>" +
                html.substring(openHtml.range.last + 1)
        }
        return SCRIPT + "\n" + html
    }
}
