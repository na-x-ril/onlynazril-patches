@file:JvmName("AmoledBridge")

package app.onlynazril.extension.tiktok

import android.webkit.WebView

/**
 * Runtime colour hooks for UI frameworks that resolve colours after the APK is patched.
 *
 * The build-time pass already rewrites XML resources and DEX constants. Lynx, Spark and WebView
 * parse colours from remote templates or CSS at runtime, so those paths are blackened here with
 * the same channel threshold and alpha rule as the resource pass.
 */
private const val DARK_MAX = 0x60

private const val CSS_SCRIPT =
    "(function(){" +
        "if(window.__morpheAmoled)return;window.__morpheAmoled=true;" +
        "var MAX=" + DARK_MAX + ";" +
        "function parse(v){if(!v)return null;" +
        "var m=v.match(/rgba?\\(\\s*([0-9.]+)[,\\s]+([0-9.]+)[,\\s]+([0-9.]+)(?:[,\\s\\/]+([0-9.]+%?))?\\s*\\)/);" +
        "if(!m)return null;var a=1;" +
        "if(m[4]){if(m[4].indexOf('%')>=0)a=parseFloat(m[4])/100;else a=parseFloat(m[4]);}" +
        "return{r:parseFloat(m[1]),g:parseFloat(m[2]),b:parseFloat(m[3]),a:a};}" +
        "function dark(v){var c=parse(v);if(!c||c.a<=0)return null;" +
        "if(Math.max(c.r,c.g,c.b)>MAX)return null;" +
        "return 'rgba(0,0,0,'+Math.round(c.a*1000)/1000+')';}" +
        "var props=['background-color','border-top-color','border-right-color'," +
        "'border-bottom-color','border-left-color','outline-color'];" +
        "function fix(el){if(!el||el.nodeType!==1)return;var tag=el.tagName;" +
        "if(tag==='IMG'||tag==='VIDEO'||tag==='CANVAS'||tag==='SVG'||tag==='PATH')return;" +
        "var style=window.getComputedStyle(el);if(!style)return;" +
        "for(var i=0;i<props.length;i++){var p=props[i],d=dark(style.getPropertyValue(p));" +
        "if(d&&el.style.getPropertyValue(p)!==d)el.style.setProperty(p,d,'important');}}" +
        "function scan(root){if(!root)return;if(root.nodeType===1)fix(root);" +
        "var nodes=root.querySelectorAll?root.querySelectorAll('*'):[];" +
        "for(var i=0;i<nodes.length;i++)fix(nodes[i]);}" +
        "function start(){scan(document.documentElement);" +
        "var obs=new MutationObserver(function(muts){for(var i=0;i<muts.length;i++){" +
        "var m=muts[i];if(m.type==='attributes'){fix(m.target);}" +
        "else{for(var j=0;j<m.addedNodes.length;j++)scan(m.addedNodes[j]);}}});" +
        "if(document.documentElement)obs.observe(document.documentElement," +
        "{childList:true,subtree:true,attributes:true,attributeFilter:['class','style']});}" +
        "if(document.readyState==='loading'){document.addEventListener('DOMContentLoaded',start);}" +
        "else{start();}})();"

/** Turns a dark ARGB colour black while keeping its alpha. */
fun darken(color: Int): Int {
    val alpha = color ushr 24
    if (alpha == 0) return color
    val red = (color shr 16) and 0xFF
    val green = (color shr 8) and 0xFF
    val blue = color and 0xFF
    val brightest = Math.max(red, Math.max(green, blue))
    if (brightest > DARK_MAX) return color
    return color and 0xFF000000.toInt()
}

/** Injects the dark-surface stylesheet into a hybrid WebView once its page has loaded. */
fun onWebPageFinished(view: WebView?, url: String?) {
    if (view == null) return
    view.post(Runnable {
        try {
            view.evaluateJavascript(CSS_SCRIPT, null)
        } catch (_: Throwable) {
            // A page that is already gone cannot be styled.
        }
    })
}
