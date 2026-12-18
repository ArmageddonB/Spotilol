package com.project.lol.webview.injections

object FetchOverride {
    const val CONTENT = """
            (function(){
                if(window.oriFetch) return;
                /* Reads the next/previous covers from the player's state machine so the
                   full-screen swipe can show them at once; preloads them. */
                window.splQueueFromState = function(j){
                    var sm = j && j.state_machine;
                    if(!sm || !sm.tracks || !sm.states){
                        if(!window.__splQueueShape && j && typeof j === 'object'){
                            window.__splQueueShape = true;
                            try { AndBridge.dbg('w', '[queue] unexpected state keys: ' + Object.keys(j).join(',') + (sm ? ' / sm: ' + Object.keys(sm).join(',') : '')); } catch(e){}
                        }
                        return;
                    }
                    function img(u){ if(!u) return null; u = String(u); var m = u.match(/^spotify:image:([0-9a-f]+)$/i); return m ? 'https://i.scdn.co/image/' + m[1] : (/^https?:/.test(u) ? u : null); }
                    function cov(tr){
                        var md = (tr && tr.metadata) || {}, best = null, bw = -1, ims = md.images || [];
                        for(var i = 0; i < ims.length; i++){ var w = ims[i].width || ims[i].height || 0; if(w > bw){ bw = w; best = ims[i]; } }
                        return img((best && best.url) || md.image_url || md.image_large_url || null);
                    }
                    function name(tr){ return (tr && tr.metadata && tr.metadata.name) || ''; }
                    if(!sm.states.length || !sm.tracks.length) return;
                    function sidx(r){
                        if(typeof r === 'number') return r;
                        if(!r || typeof r !== 'object') return null;
                        if(typeof r.state_index === 'number') return r.state_index;
                        if(r.state_ref) return sidx(r.state_ref);
                        if(typeof r.state_id === 'string'){ for(var k = 0; k < sm.states.length; k++){ if(sm.states[k] && sm.states[k].state_id === r.state_id) return k; } }
                        return null;
                    }
                    var ref = j.updated_state_ref || sm.updated_state_ref || j.state_ref || null;
                    var idx = sidx(ref);
                    if(idx == null || !sm.states[idx]){
                        /* No pointer to the current state: find it by the playing title. */
                        var tl = (typeof track === 'string') ? track.trim().toLowerCase() : '';
                        for(var si = 0; si < sm.states.length && idx == null && tl; si++){
                            var stc = sm.states[si], trc = stc && sm.tracks[stc.track];
                            if(name(trc).trim().toLowerCase() === tl) idx = si;
                        }
                    }
                    var st = (idx != null) ? sm.states[idx] : null;
                    function via(tn){
                        var tr = st && st.transitions && st.transitions[tn];
                        var i2 = sidx(tr);
                        var s2 = (i2 != null) ? sm.states[i2] : null;
                        return (s2 && typeof s2.track === 'number') ? sm.tracks[s2.track] : null;
                    }
                    var cur = (st && typeof st.track === 'number') ? sm.tracks[st.track] : null;
                    var nx = via('skip_next') || via('advance'), pv = via('skip_prev');
                    var q = { cur: cov(cur), next: cov(nx), prev: cov(pv), nextName: name(nx), prevName: name(pv), at: Date.now() };
                    window.__splQueue = q;
                    if(!q.next && !q.prev && !window.__splQueueMd && sm.states.length > 1){
                        window.__splQueueMd = true;
                        try {
                            var t0 = sm.tracks[0] || {}, md0 = t0.metadata || {};
                            AndBridge.dbg('w', '[queue] no covers; keys=' + Object.keys(j).join(',') + ' sm=' + Object.keys(sm).join(',') + ' ref=' + JSON.stringify(ref) + ' idx=' + idx + ' state=' + JSON.stringify(st || sm.states[0] || {}).slice(0, 400) + ' track keys=' + Object.keys(t0).join(',') + ' metadata=' + JSON.stringify(md0).slice(0, 400));
                        } catch(e){}
                    }
                    [q.next, q.prev].forEach(function(u){ if(u){ try{ var im = new Image(); im.src = u; }catch(e){} } });
                    if(window.__splQueueLogged !== (q.nextName + '|' + q.prevName)){
                        window.__splQueueLogged = q.nextName + '|' + q.prevName;
                        try { AndBridge.dbg('s', '[queue] states=' + sm.states.length + ' idx=' + idx + ' next="' + q.nextName + '" ' + (q.next ? 'cover' : 'no cover') + ' prev="' + q.prevName + '" ' + (q.prev ? 'cover' : 'no cover')); } catch(e){}
                    }
                };
                window.splOpHashes = window.splOpHashes || {};
                window.__splLocalDevId = window.__splLocalDevId || null;
                window.__splActiveDevId = window.__splActiveDevId || null;
                window.__splRemoteActive = function(){
                    try {
                        return !!(window.__splLocalDevId && window.__splActiveDevId && window.__splActiveDevId !== window.__splLocalDevId);
                    } catch(e){ return false; }
                };
                // Audio-only mode ("Video Podcasts" switched off): register the
                // player with Spotify as a device that can't play video, so
                // Spotify serves the audio version of video podcasts and
                // music videos instead of switching back to video.
                window.splAudioOnlyBody = function(body){
                    try {
                        var j = JSON.parse(body);
                        var caps = j && j.device && j.device.capabilities;
                        if(!caps){
                            if(!window.__splAoWarned){
                                window.__splAoWarned = true;
                                try { AndBridge.dbg('w', '[audio-only] no capabilities in device registration; keys=' + Object.keys(j || {}).join(',')); } catch(e){}
                            }
                            return body;
                        }
                        var before = caps.video_playback;
                        caps.video_playback = false;
                        var removed = [];
                        if(Array.isArray(caps.manifest_formats)){
                            caps.manifest_formats = caps.manifest_formats.filter(function(f){
                                var isVideo = /video/i.test(String(f));
                                if(isVideo) removed.push(f);
                                return !isVideo;
                            });
                        }
                        try { AndBridge.dbg('s', '[audio-only] device registered without video: video_playback ' + before + ' -> false, removed formats: ' + (removed.join(',') || 'none')); } catch(e){}
                        return JSON.stringify(j);
                    } catch(e){ return body; }
                };
                window.splAudioOnlyUrl = function(u){
                    if(u.indexOf('manifestFileFormat=') === -1) return u;
                    var qi = u.indexOf('?');
                    if(qi === -1) return u;
                    var parts = u.slice(qi + 1).split('&');
                    var kept = parts.filter(function(p){ return !(p.indexOf('manifestFileFormat=') === 0 && /video/i.test(p)); });
                    if(kept.length === parts.length) return u;
                    if(!window.__splAoUrlLogged){
                        window.__splAoUrlLogged = true;
                        try { AndBridge.dbg('s', '[audio-only] media request: dropped ' + (parts.length - kept.length) + ' video format(s)'); } catch(e){}
                    }
                    return u.slice(0, qi + 1) + kept.join('&');
                };
                var orig = window.fetch.bind(window);
                window.oriFetch = orig;
                window.fetch = function(input, init) {
                    if(init && init.headers) {
                        var h = init.headers;
                        var auth, cliTok;
                        if(typeof h.get === 'function') {
                            auth = h.get('Authorization') || h.get('authorization');
                            cliTok = h.get('Client-Token') || h.get('client-token');
                        } else {
                            auth = h.Authorization || h.authorization;
                            cliTok = h['Client-Token'] || h['client-token'];
                        }
                        if(auth && typeof auth === 'string') {
                            window.spotAuthToken = auth.indexOf('Bearer ')===-1 ? 'Bearer '+auth.replace(/^Bearer\s+/i,'') : auth;
                        }
                        if(cliTok) {
                            window.spotCliToken = cliTok;
                        }
                    }
                    var url = typeof input==='string' ? input : (input ? input.url : '');
                    if(window.__splAudioOnly && url && url.indexOf) {
                        if(url.indexOf('/track-playback/v1/devices') !== -1 && url.indexOf('/state') === -1
                                && init && typeof init.body === 'string' && init.body.indexOf('capabilities') !== -1) {
                            init = Object.assign({}, init, { body: window.splAudioOnlyBody(init.body) });
                        }
                        if(url.indexOf('/track-playback/v1/media/') !== -1) {
                            var aoUrl = window.splAudioOnlyUrl(url);
                            if(aoUrl !== url) {
                                url = aoUrl;
                                input = (typeof input === 'string') ? aoUrl : new Request(aoUrl, input);
                            }
                        }
                    }
                    if(url && url.indexOf) {
                        var m = url.match(/\/from\/([A-Za-z0-9_-]+)\/to\/([A-Za-z0-9_-]+)/);
                        if(m && m[1]) window.spotDevId = m[1];
                        if(m && m[1] && !window.__splLocalDevId) window.__splLocalDevId = m[1];
                        if(m && m[2]) window.__splActiveDevId = m[2];
                        var m2 = url.match(/connect-state\/v1\/player\/(?:command|transfer)\/from\/([A-Za-z0-9_-]+)\/to\/([A-Za-z0-9_-]+)/);
                        if(m2 && m2[2]) { window.spotDevId = m2[2]; window.__splActiveDevId = m2[2]; }
                        var m3 = url.match(/\/track-playback\/v1\/devices/);
                        if(m3 && init && init.body) {
                            try {
                                var pb = typeof init.body==='string' ? JSON.parse(init.body) : init.body;
                                if(pb && pb.device && pb.device.device_id) {
                                    if(!window.__splLocalDevId) window.__splLocalDevId = pb.device.device_id;
                                    if(pb.device.device_id!==window.spotDevId) window.spotDevId = pb.device.device_id;
                                }
                            } catch(e){}
                        }
                        var m4 = url.match(/connect-state\/v1\/player\/command/);
                        if(m4 && init && init.headers) {
                            var body = init.body;
                            if(body && typeof body==='string') {
                                try {
                                    var j = JSON.parse(body);
                                    if(j && j.command && j.command.context && j.command.context.uri) {
                                        var m5 = j.command.context.uri.match(/spotify:track:([A-Za-z0-9]+)/);
                                        if(m5) {
                                            window.lastPlayedTrack = m5[1];
                                        }
                                    }
                                } catch(e){}
                            }
                        }
                    }
                    var method = (init && init.method) ? String(init.method).toUpperCase() : 'GET';
                    var gqlOp = null;
                    if(!window.__splOwnCall && url && url.indexOf && url.indexOf('api-partner.spotify.com/pathfinder/v2/query') !== -1 && init && init.body) {
                        try {
                            var qb = typeof init.body==='string' ? JSON.parse(init.body) : init.body;
                            if(qb && qb.operationName && qb.extensions && qb.extensions.persistedQuery && qb.extensions.persistedQuery.sha256Hash) {
                                window.splOpHashes[qb.operationName] = qb.extensions.persistedQuery.sha256Hash;
                                gqlOp = qb.operationName;
                            }
                        } catch(e){}
                    }
                    if(url && url.indexOf && (url.indexOf('connect-state') !== -1 || url.indexOf('melody/v1/msg') !== -1 || url.indexOf('/track-playback/') !== -1) && window.mngFetch) {
                        var mp = window.mngFetch(input, init);
                        if(url.indexOf('/track-playback/v1/devices/') !== -1) {
                            mp.then(function(resp){
                                try { resp.text().then(function(t){ try { window.splQueueFromState(JSON.parse(t)); } catch(e){} }); } catch(e){}
                            }).catch(function(){});
                        }
                        return mp;
                    }
                    if(window.ffDone && url && url.indexOf && url.indexOf('/track-playback/') !== -1 && method === 'PUT' && init && init.body && !window.__splRemoteActive()) {
                        try {
                            var pb = typeof init.body === 'string' ? JSON.parse(init.body) : init.body;
                            if(pb && pb.state_ref && pb.state_ref.paused === true && window.playing) {
                                window.actPlayPause(false);
                            } else if(pb && pb.state_ref && pb.state_ref.paused === false && !window.playing) {
                                window.actPlayPause(true);
                            }
                        } catch(e){}
                    }
                    var p = orig.call(window, input, init);
                    if(gqlOp === 'canvas' && window.__splFullPlayer) {
                        return p.then(function(resp){
                            return resp.clone().json().then(function(j){
                                if(j && j.data && j.data.trackUnion) j.data.trackUnion.canvas = null;
                                return new Response(JSON.stringify(j), {status: resp.status, statusText: resp.statusText, headers: resp.headers});
                            }).catch(function(){ return resp; });
                        });
                    }
                    if(url && url.indexOf && url.indexOf('/track-playback/v1/devices/') !== -1) {
                        p.then(function(resp){
                            try { resp.clone().text().then(function(t){ try { window.splQueueFromState(JSON.parse(t)); } catch(e){} }); } catch(e){}
                        });
                    }
                    if(url && url.indexOf && url.indexOf('/metadata/4/track/') !== -1) {
                        p.then(function(resp){
                            try {
                                resp.clone().text().then(function(t){
                                    try {
                                        var j = JSON.parse(t);
                                        if(j && j.canonical_uri) {
                                            var tid = j.canonical_uri.replace('spotify:track:','');
                                            var cg = j.album && j.album.cover_group && j.album.cover_group.image;
                                            window.__splTrackMeta = window.__splTrackMeta || {};
                                            window.__splTrackMeta[tid] = {
                                                uri: j.canonical_uri,
                                                name: j.name || null,
                                                artist: (j.artist && j.artist.length) ? j.artist[0].name : null,
                                                album: (j.album) ? j.album.name : null,
                                                cover: (cg && cg.length) ? 'https://i.scdn.co/image/' + cg[0].file_id : null,
                                                trackNumber: (typeof j.number === 'number' && j.number > 0) ? j.number : null,
                                                discNumber: (typeof j.disc_number === 'number' && j.disc_number > 0) ? j.disc_number : null,
                                                year: (j.album && j.album.date && j.album.date.year) ? j.album.date.year : null
                                            };
                                            var splPlayingId = (typeof window.splPlayingTrackId === 'function')
                                                ? window.splPlayingTrackId()
                                                : (window.splTrackId || null);
                                            if(!splPlayingId || tid === splPlayingId) {
                                                window.__curTrackUri = j.canonical_uri;
                                                window.__curTrackId = tid;
                                                window.__curTrackName = j.name || null;
                                                window.__curTrackArtist = (j.artist && j.artist.length) ? j.artist[0].name : null;
                                                window.__curTrackAlbum = (j.album) ? j.album.name : null;
                                                if(cg && cg.length) window.__curTrackCover = 'https://i.scdn.co/image/' + cg[0].file_id;
                                                window.lastState = null;
                                                if(window.updMedia && typeof track !== 'undefined'){ try{ window.updMedia(); }catch(e){} }
                                            }
                                        }
                                    } catch(e){}
                                });
                            } catch(e){}
                        });
                    }
                    return p;
                };
            })();
        
    """
}
