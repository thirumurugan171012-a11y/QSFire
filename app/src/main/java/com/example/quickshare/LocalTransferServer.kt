package com.example.quickshare

import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalTransferServer(private val folder: File, private val pin: String) : NanoHTTPD("0.0.0.0", 8765) {
    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.method == Method.GET && session.uri == "/" -> html(PAGE)
                session.method == Method.GET && session.uri == "/list" -> listFiles(session)
                session.method == Method.GET && session.uri == "/download" -> download(session)
                session.method == Method.POST && session.uri == "/upload" -> upload(session)
                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Transfer failed: ${e.message ?: "unknown error"}")
        }
    }

    private fun authorized(session: IHTTPSession): Boolean = session.parameters["pin"]?.firstOrNull() == pin

    private fun listFiles(session: IHTTPSession): Response {
        if (!authorized(session)) return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Incorrect PIN")
        val array = JSONArray()
        folder.listFiles()?.filter { it.isFile }?.forEach { f ->
            array.put(JSONObject().put("name", f.name).put("size", f.length()))
        }
        return newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", array.toString())
    }

    private fun download(session: IHTTPSession): Response {
        if (!authorized(session)) return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Incorrect PIN")
        val name = session.parameters["name"]?.firstOrNull() ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Missing filename")
        val file = safeFile(name)
        if (!file.isFile) return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "File not found")
        val response = newChunkedResponse(Response.Status.OK, getMimeTypeForFile(file.name), FileInputStream(file))
        response.addHeader("Content-Disposition", "attachment; filename=\"${file.name.replace("\"", "") }\"")
        return response
    }

    private fun upload(session: IHTTPSession): Response {
        val tempFiles = HashMap<String, String>()
        session.parseBody(tempFiles)
        if (session.parameters["pin"]?.firstOrNull() != pin) return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Incorrect PIN")
        val tempPath = tempFiles["file"] ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "No file selected")
        val temp = File(tempPath)
        if (!temp.isFile) return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Uploaded temporary file is missing")
        val suppliedName = session.parameters["file"]?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "upload_${System.currentTimeMillis()}.bin"
        val cleanName = suppliedName.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120).ifBlank { "received_file.bin" }
        var target = safeFile(cleanName)
        if (target.exists()) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            target = safeFile("${stamp}_$cleanName")
        }
        FileInputStream(temp).use { input -> FileOutputStream(target).use { output -> input.copyTo(output) } }
        return newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", "Uploaded: ${target.name}")
    }

    private fun safeFile(name: String): File {
        val root = folder.canonicalFile
        val candidate = File(root, name).canonicalFile
        require(candidate.parentFile == root) { "Invalid filename" }
        return candidate
    }

    private fun html(body: String) = newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", body)

    companion object {
        private val PAGE = """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>Quick Share</title>
<style>body{font:17px Arial,sans-serif;max-width:680px;margin:30px auto;padding:0 18px;color:#17212b}h1{color:#0876b9}input,button{font-size:17px;padding:12px;margin:7px 0}button{background:#0876b9;color:white;border:0;border-radius:8px}#status{margin:12px 0;color:#0876b9}li{margin:10px 0;overflow-wrap:anywhere}</style></head>
<body><h1>Quick Share</h1><p>Enter the six-digit PIN shown on the receiving device.</p>
<label>PIN <input id="pin" inputmode="numeric" maxlength="6" autocomplete="off"></label><br>
<button onclick="loadFiles()">Show received files</button><h3>Upload a file</h3>
<input type="file" id="file"><br><button onclick="sendFile()">Upload file</button><div id="status"></div><h3>Files on this device</h3><ul id="files"></ul>
<script>
const $=id=>document.getElementById(id);let currentPin='';
function formatBytes(n){if(n<1024)return n+' B';let u=['KB','MB','GB','TB'];let i=-1;do{n/=1024;i++;}while(n>=1024&&i<u.length-1);return n.toFixed(1)+' '+u[i];}
async function loadFiles(){currentPin=$('pin').value.trim();if(!/^\d{6}$/.test(currentPin)){alert('Enter the six-digit PIN');return;}let r=await fetch('/list?pin='+encodeURIComponent(currentPin));if(!r.ok){$('status').textContent='PIN incorrect or server unavailable';return;}let a=await r.json();$('files').innerHTML='';a.forEach(f=>{let li=document.createElement('li');let link=document.createElement('a');link.textContent=f.name+' ('+Math.ceil(f.size/1024)+' KB)';link.href='/download?pin='+encodeURIComponent(currentPin)+'&name='+encodeURIComponent(f.name);li.appendChild(link);$('files').appendChild(li);});$('status').textContent=a.length+' file(s) available.';}
async function sendFile(){currentPin=$('pin').value.trim();let f=$('file').files[0];if(!/^\d{6}$/.test(currentPin)){alert('Enter the six-digit PIN');return;}if(!f){alert('Choose a file first');return;}let data=new FormData();data.append('pin',currentPin);data.append('file',f,f.name);$('status').textContent='Uploading '+f.name+' ('+formatBytes(f.size)+')…';try{let r=await fetch('/upload',{method:'POST',body:data});$('status').textContent=await r.text();if(r.ok){$('file').value='';loadFiles();}}catch(e){$('status').textContent='Upload failed: '+e;}}
</script></body></html>
        """.trimIndent()
    }
}
