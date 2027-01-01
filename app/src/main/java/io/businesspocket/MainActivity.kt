package io.businesspocket

import android.os.*
import androidx.compose.animation.core.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import android.content.*
import android.net.Uri
import android.hardware.biometrics.BiometricPrompt
import android.util.Base64
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.room.Room
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.input.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.*
import androidx.compose.material3.*
import kotlinx.coroutines.*
import org.json.*
import java.net.URL
import java.util.*
import java.text.DateFormat

fun money(n:Long)="SEK "+String.format(Locale.US,"%,.2f",n/100.0)
fun cents(s:String)=s.trim().replace(',','.').toBigDecimal().movePointRight(2).longValueExact().also{require(it in 0..10000000000)}
fun date(t:Long)=DateFormat.getDateTimeInstance().format(Date(t))
fun encode(data:ByteArray)=Base64.encodeToString(data,Base64.NO_WRAP)
val wide=Modifier.fillMaxWidth()
val mint=Color(0xff66eac1)
@Composable fun Field(label:String,v:String,secret:Boolean=false,change:(String)->Unit){
 OutlinedTextField(v,{if(it.length<=80)change(it)},wide,label={Text(label)},singleLine=true,
 visualTransformation=if(secret)PasswordVisualTransformation() else VisualTransformation.None,
 keyboardOptions=KeyboardOptions(keyboardType=if(secret)KeyboardType.Password else if(label.contains("SEK"))KeyboardType.Decimal else if(label=="Percentage"||label=="Units on hand"||label=="Quantity"||label=="Units received")KeyboardType.Number else KeyboardType.Text))
}
@Composable fun Panel(body:@Composable ColumnScope.()->Unit){
 Surface(wide,shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surfaceContainer){
  Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
 }
}
@Composable fun Action(label:String,go:()->Unit){Button(go,wide.heightIn(min=48.dp)){Text(label)}}

class MainActivity:ComponentActivity(){
 private val records by lazy{Room.databaseBuilder(applicationContext,Books::class.java,"pocket.db").build().records()}
 private var locked by mutableStateOf(true)
 private var protected=false
 override fun onStop(){super.onStop();if(protected)locked=true}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
  enableEdgeToEdge()
  setContent{
   var raw by remember{mutableStateOf("")}
   var busy by remember{mutableStateOf(false)}
   val scope=rememberCoroutineScope()
   val snack=remember{SnackbarHostState()}
   fun tell(msg:String){scope.launch{snack.showSnackbar(msg)}}
   fun runJob(job:suspend ()->Unit){
    if(busy)return
    busy=true
    scope.launch{
     try{job()}catch(e:Exception){tell(e.message?:"Unable to complete operation")}
     finally{busy=false}
    }
   }
   suspend fun persist(value:String){
    withContext(Dispatchers.IO){records.save(seal(deviceKey(),value.toByteArray()))}
    raw=value
    protected=JSONObject(value).has("pin")
   }
   LaunchedEffect(Unit){
    runJob{
     raw=withContext(Dispatchers.IO){records.read()?.let{String(openVault(deviceKey(),it))}?:JSONObject().put("books",JSONArray()).toString()}
     protected=JSONObject(raw).has("pin")
     locked=protected
    }
   }
   val root=remember(raw){JSONObject(raw.ifEmpty{"{}"})}
   val dark=root.optBoolean("dark",isSystemInDarkTheme())
   MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=mint,background=Color(0xff0d191b),surfaceContainer=Color(0xff19292c))
    else lightColorScheme(primary=Color(0xff006953),background=Color(0xfff3f7f6),surfaceContainer=Color.White)){
    Scaffold(snackbarHost={SnackbarHost(snack)}){padding->
     Column(Modifier.padding(padding).imePadding().fillMaxSize()){
      
       var pass by remember{mutableStateOf("")}
       val save=rememberLauncherForActivityResult(CreateDocument("application/octet-stream")){uri->
        if(uri!=null)runJob{withContext(Dispatchers.IO){contentResolver.openOutputStream(uri,"wt")!!.use{it.write(backup(pass,raw.toByteArray()))}};pass="";tell("Backup saved")}
       }
       val load=rememberLauncherForActivityResult(OpenDocument()){uri->
        if(uri!=null)runJob{
         val value=withContext(Dispatchers.IO){String(restore(pass,contentResolver.openInputStream(uri)!!.use{it.readBytes()}))}
         JSONObject(value).getJSONArray("books").rows().forEach{it.getJSONArray("events");it.getJSONArray("items")}
         persist(value);pass="";locked=protected;tell("Restored")
        }
       }
      if(raw.isEmpty())Text("Opening encrypted books…")
      else if(locked){
       var code by remember{mutableStateOf("")}
       Column(Modifier.padding(24.dp)){Spacer(Modifier.height(60.dp))
       Text("BusinessPocket",style=MaterialTheme.typography.headlineLarge)
       Field("PIN",code,true){code=it}
       Action("Unlock"){
        runJob{
         val hash=withContext(Dispatchers.Default){encode(derive(code,Base64.decode(root.getString("salt"),0)))}
         if(hash==root.getString("pin"))locked=false else{delay(1800);tell("Incorrect PIN")}
        }
       }
       if(root.optBoolean("bio"))Action("Use biometrics"){
        BiometricPrompt.Builder(this@MainActivity).setTitle("Unlock BusinessPocket").setNegativeButton("Cancel",mainExecutor){_,_->}.build()
         .authenticate(CancellationSignal(),mainExecutor,object:BiometricPrompt.AuthenticationCallback(){
          override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){locked=false}
          override fun onAuthenticationError(errorCode:Int,errString:CharSequence){tell(errString.toString())}
         })
       }
      }}else{
       fun commit(){val value=root.toString();runJob{persist(value)}}
       val books=root.getJSONArray("books")
       val b=books.optJSONObject(root.optInt("active"))
       var page by remember{mutableStateOf("Home")}
       var section by remember{mutableStateOf("")}
       BackHandler(page!="Home"){page="Home";section=""}
       if(b!=null)Row(wide.padding(horizontal=20.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
        Text(when(page){"Home"->"Overview";"Sell"->"Register";"Stock"->"Products";"Jars"->"Jars";else->"Settings"},fontSize=24.sp,fontWeight=FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f),contentAlignment=Alignment.CenterEnd){
         TextButton({page="More";section="Businesses"}){Text(b.getString("name")+" ▾",maxLines=1,overflow=TextOverflow.Ellipsis)}
        }
       }
       Box(Modifier.weight(1f).fillMaxWidth()){
        key(root.optInt("active")){
         val cart=remember{mutableStateMapOf<Int,Int>()}
         AnimatedContent(if(b==null)"More" else page,transitionSpec={
          val direction=if(destinations.indexOf(targetState)>destinations.indexOf(initialState))1 else -1
          (fadeIn(tween(190))+slideInHorizontally(tween(270)){direction*it/10}) togetherWith
           (fadeOut(tween(115))+slideOutHorizontally(tween(180)){-direction*it/14}) using null
         },label="Page"){p->
          if(p=="More"){
           Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=18.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(b==null){
             Spacer(Modifier.height(54.dp))
             Text("BusinessPocket",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
             Text("Set up your first business. Your records stay on this device.",color=colors.onSurfaceVariant)
            }
            fun toggle(name:String){section=if(section==name)"" else name}
            Fold(if(b==null)"Get started" else "Businesses",if(b==null)"Choose a name" else "Switch or add a business",b==null||section=="Businesses",{toggle("Businesses")}){
            books.rows().forEachIndexed{i,x->TextButton({root.put("active",i);commit();page="Home"}){Text(x.getString("name"))}}
            var name by remember{mutableStateOf("")}
            Field("Business name",name){name=it}
            Action("Create business"){if(name.isNotBlank()){root.put("active",books.length());books.put(business(name.trim()));commit();page="Home"}}
           }
           if(b!=null)Fold("Security & appearance","Dark mode, PIN and fingerprint",section=="Security & appearance",{toggle("Security & appearance")}){
            Action(if(dark)"Use light mode" else "Use dark mode"){root.put("dark",!dark);commit()}
            var pin by remember{mutableStateOf("")}
            Field("New PIN · 6–12 digits",pin,true){pin=it}
            Action("Set PIN and lock"){
             if(pin.matches(Regex("[0-9]{6,12}")))runJob{
              val s=salt()
              root.put("salt",encode(s)).put("pin",withContext(Dispatchers.Default){encode(derive(pin,s))})
              persist(root.toString());locked=true
             } else tell("Enter 6–12 digits")
            }
            if(protected){
             Action(if(root.optBoolean("bio"))"Disable biometrics" else "Allow fingerprint / biometrics"){root.put("bio",!root.optBoolean("bio"));commit()}
             Action("Lock now"){locked=true}
            }
           }
           Fold("Backups","Export or restore all businesses",section=="Backups",{toggle("Backups")}){
            Field("Backup password · 10+ characters",pass,true){pass=it}
            Action("Export backup"){if(pass.length>=10)save.launch("BusinessPocket.bp") else tell("Use at least 10 characters")}
            var confirm by remember{mutableStateOf(false)}
            Action("Restore backup"){confirm=true}
            if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Replace all local books and PIN?")},confirmButton={TextButton({confirm=false;load.launch(arrayOf("*/*"))}){Text("Choose backup")}})
           }
           if(b!=null)Fold("Updates","BusinessPocket 1.4.0",section=="Updates",{toggle("Updates")}){
            var repo by remember{mutableStateOf(root.optString("repo","modiammar6-gif/BusinessPocket"))}
            Field("GitHub owner/repository",repo){repo=it}
            Action("Check for updates"){
             if(repo.matches(Regex("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+")))runJob{
              root.put("repo",repo);persist(root.toString())
              val tag=withContext(Dispatchers.IO){JSONObject(URL("https://api.github.com/repos/$repo/releases/latest").readText()).getString("tag_name")}
              tell("Installed 1.4.0 · Latest $tag")
             }else tell("Enter owner/repository")
            }
            if(repo.isNotBlank())Action("View releases"){startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+repo+"/releases")))}
           }
           }
          }else if(b!=null)Ledger(b,p,cart,::commit,::tell){page=it}
         }
        }
        if(busy)Box(Modifier.matchParentSize().clickable(enabled=true){}){LinearProgressIndicator(wide)}
       }
       if(b!=null)Dock(page){page=it;section=""}
      }
     }
    }
   }
  }
 }
}
