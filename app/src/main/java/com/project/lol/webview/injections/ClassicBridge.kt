package com.project.lol.webview.injections

object ClassicBridge {
    const val CONTENT = """
        (function(){
            window.__splNfCb = window.__splNfCb || {};
            window.__splNfSeq = window.__splNfSeq || 0;
            window.__splNfDone = function(id, raw){
                var cb = window.__splNfCb[id];
                if(cb){ delete window.__splNfCb[id]; cb(raw); }
            };
            window.splNativeCall = function(url, payload){
                if(typeof AndBridge.nFetchAsync !== 'function'){
                    return Promise.resolve(AndBridge.nFetch(url, payload));
                }
                return new Promise(function(resolve){
                    var id = 'n' + (++window.__splNfSeq);
                    var guard = setTimeout(function(){
                        if(window.__splNfCb[id]){
                            delete window.__splNfCb[id];
                            resolve(JSON.stringify({status: 0, body: 'native fetch timeout', headers: {}}));
                        }
                    }, 30000);
                    window.__splNfCb[id] = function(raw){ clearTimeout(guard); resolve(raw); };
                    try {
                        AndBridge.nFetchAsync(id, url, payload);
                    } catch(e){
                        clearTimeout(guard);
                        delete window.__splNfCb[id];
                        resolve(AndBridge.nFetch(url, payload));
                    }
                });
            };
            window.mngFetch = async function(url, opts){
                var o = opts || {};
                var h = o.headers || {};
                var headers = {};
                if(typeof h.forEach === 'function') {
                    h.forEach(function(v,k){ headers[k]=v; });
                } else if(typeof h.get === 'function') {
                    try {
                        headers['Authorization'] = h.get('Authorization');
                        headers['Client-Token'] = h.get('Client-Token');
                        headers['Content-Type'] = h.get('Content-Type');
                    } catch(e){}
                } else {
                    headers = h;
                }
                var body = null;
                if(o.body) {
                    body = (typeof o.body === 'string') ? o.body : JSON.stringify(o.body);
                }
                var raw = await window.splNativeCall(url, JSON.stringify({
                    method: o.method || 'GET',
                    headers: headers,
                    body: body
                }));
                var data;
                try { data = JSON.parse(raw); }
                catch(e) { throw new Error('Bad native response: ' + raw); }
                if(!data || data.status === 0) {
                    throw new Error('network error: ' + (data ? data.body : 'unknown'));
                }
                return {
                    status: data.status,
                    ok: data.status >= 200 && data.status < 300,
                    headers: new Headers(data.headers || {}),
                    url: url,
                    json: function(){ return Promise.resolve(JSON.parse(data.body || '{}')); },
                    text: function(){ return Promise.resolve(data.body || ''); },
                    arrayBuffer: function(){ return Promise.resolve(new TextEncoder().encode(data.body || '').buffer); },
                    clone: function(){ return this; }
                };
            };
        })();
    
    """
}
