package local.pocketcart

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.view.accessibility.*
import android.widget.TextView
import kotlin.math.abs

internal const val AMAZON="in.amazon.mShop.android.shopping"
internal const val LOGO="Amazon Now Logo"
internal const val DETAILS="View details for "
internal fun AccessibilityNodeInfo.label()=(contentDescription ?: text)?.toString()?.trim().orEmpty()
internal fun AccessibilityNodeInfo.walk(limit:Int):List<AccessibilityNodeInfo> {
    val result=ArrayList<AccessibilityNodeInfo>()
    fun visit(node:AccessibilityNodeInfo,level:Int) {
        if(level>45 || node.isPassword || node.packageName!=AMAZON) return
        result.add(node)
        for(i in 0 until node.childCount) {
            if(result.size>=limit) break
            node.getChild(i)?.let { visit(it,level+1) }
        }
    }
    visit(this,0)
    return result
}

class Bubble:AccessibilityService() {
    companion object {
        internal var pending:Scan?=null
        internal var result:String?=null
        internal var ready:Plan?=null
        internal var panelVisible=false
        internal var active:Bubble?=null
        fun panel(open:Boolean) {
            panelVisible=open
            if(open) active?.cancelMove()
            if(open) active?.hide() else active?.schedule(350)
        }
    }
    private val sensitive=Regex("""\b(password|OTP|payment|place order|pay now|checkout|sign in|card number)\b""",RegexOption.IGNORE_CASE)
    private val handler=Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val data by lazy { Store(this) }
    private val size by lazy { (56*resources.displayMetrics.density).toInt() }
    private var icon:TextView?=null
    private var observedItemsAt=0L
    private var lastNow=-1
    private var lastSeen=0L
    private val check=Runnable { refresh() }

    override fun onAccessibilityEvent(event:AccessibilityEvent) {
        if(event.packageName!=AMAZON) return
        retryUntil=SystemClock.elapsedRealtime()+4000
        if(!scheduled) schedule(150)
    }
    private var scheduled=false
    private var retryUntil=0L
    private fun schedule(ms:Long) {
        handler.removeCallbacks(check)
        scheduled=true
        handler.postDelayed(check,ms)
    }
    private fun hide() {
        handler.removeCallbacks(check)
        scheduled=false
        icon?.let { runCatching { wm.removeViewImmediate(it) } }
        icon=null
    }
    override fun onDestroy(){ cancelMove();active=null;hide(); super.onDestroy() }
    override fun onInterrupt(){ cancelMove();hide() }

    override fun onServiceConnected() { active=this;schedule(300) }
    private fun screen(root:AccessibilityNodeInfo):String? {
        if(root.packageName!=AMAZON) { lastNow=-1; return null }
        val header=root.walk(64)
        if(header.any { it.className=="android.widget.EditText" && it.isFocused }) return null
        val markers=header.asSequence().filter { it.className!="android.widget.EditText" }
            .map { it.label() }.filter { it.length<=65 }.toSet()
        if(markers.any { sensitive.containsMatchIn(it) }) {
            lastNow=-1
            return null
        }
        if(LOGO in markers) {
            lastNow=root.windowId
            lastSeen=SystemClock.elapsedRealtime()
            return "list"
        }
        if(lastNow==root.windowId && SystemClock.elapsedRealtime()-lastSeen<120000 &&
            "Close bottom sheet" in markers) {
            val controls=root.walk(220).filter { it.className=="android.widget.Button" }.map { it.label() }
            val quantity="Decrease quantity" in controls && "Increase quantity" in controls
            if(("Add to Cart" in controls || quantity) && "Share product" in controls &&
                controls.none { sensitive.containsMatchIn(it) }) return "detail"
        }
        return null
    }

    private fun refresh() {
        scheduled=false
        if(moving!=null) return
        if(panelVisible){ hide();return }
        val type=runCatching { rootInActiveWindow?.let(::screen) }.getOrNull()
        if(type==null){
            hide()
            if(SystemClock.elapsedRealtime()<retryUntil) schedule(450)
            return
        }
        retryUntil=SystemClock.elapsedRealtime()+4000
        if(icon==null) runCatching { show() }.onFailure { hide() }
        if(icon!=null) schedule(650)
    }

    private fun collect(root:AccessibilityNodeInfo,type:String):Scan {
        val nodes=root.walk(800).filter { it.isVisibleToUser && it.className!="android.widget.EditText" }
        if(nodes.any { sensitive.containsMatchIn(it.label()) }) return Scan()
        val buttons=nodes.filter { it.className=="android.widget.Button" }
        val count=buttons.mapNotNull { sharedCount(it.label()) }.maxOrNull()
        if(type=="list"){
            if(count!=null) observedItemsAt=if(count>0) SystemClock.elapsedRealtime() else 0L
            val names=buttons.filter {
                val b=Rect()
                it.getBoundsInScreen(b)
                b.width()>size && b.height()>size && b.top>0 && b.bottom<resources.displayMetrics.heightPixels &&
                    it.label().startsWith(DETAILS)
            }.map { it.label().removePrefix(DETAILS) }.distinct().take(20)
            val header=root.walk(55).singleOrNull { it.className=="android.widget.Button" && it.label().startsWith("View/Change") }
            return Scan(names,count=count,home=header!=null,recipient=recipientOf(header?.label()))
        }
        val existing=root.walk(220).any { it.className=="android.widget.Button" && it.label()=="Decrease quantity" }
        val recent=observedItemsAt>0 && SystemClock.elapsedRealtime()-observedItemsAt<120000
        return detail(nodes.filter { it.className=="android.widget.TextView" }.map { it.label() })
            .copy(count=count,occupied=existing || recent)
    }

    private fun open() {
        val scan=runCatching {
            val root=rootInActiveWindow ?: return
            collect(root,screen(root) ?: return)
        }.getOrNull() ?: return
        pending=scan
        panelVisible=true
        hide()
        startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private var moving:Move?=null
    private var deadline=0L
    private var currentWindow=-1
    private var busy=false

    private var lastStage:Stage?=null
    private val tick=Runnable {
        runCatching { advance() }.onFailure { done("Amazon changed screens. Review your cart before trying again.") }
    }
    fun begin(move:Move):Boolean {
        if(moving!=null || !panelVisible || move.items.isEmpty()) return false
        if(move.writing && recipientOf(move.plan?.address)!=Recipient.ALLOWED) return false
        if(move.writing && move.items.any { it.pack.isBlank() || it.price==null }) return false
        if(move.plan!=null && SystemClock.elapsedRealtime()-move.plan.created !in 0L..90000L) return false
        moving=move
        ready=null
        currentWindow=-1
        lastStage=null
        busy=false
        deadline=SystemClock.elapsedRealtime()+11000
        handler.postDelayed(tick,650)
        return true
    }
    private fun trace(m:Move,status:String) {
        if(m.previewOnly) android.util.Log.d("PocketPreview","row="+m.index+" option="+m.candidate+" stage="+m.stage+" "+status)
    }
    private fun cancelMove(){
        if(moving==null) return
        moving=null
        handler.removeCallbacks(tick)
        hide()
    }
    private fun done(message:String?=null,returnPanel:Boolean=true){
        val m=moving ?: return
        trace(m,if(message==null) "PASS" else "STOP")
        cancelMove()
        if(returnPanel){
            if (message==null && !m.writing && !m.previewOnly) {
                ready=Plan(m.checked.toList(),requireNotNull(m.location),SystemClock.elapsedRealtime())
            } else if(message==null && m.writing) {
                data.step=m.items.size
            }
            result=message?.let { it+if(m.written) " Some items may already be in Amazon. Do not restart until you check." else " Nothing was added." }
                ?: if(m.writing) "Items added. Review the full Amazon cart and delivery address yourself before ordering."
                else if(m.previewOnly) "All products matched. Nothing was added to Amazon." else null
            panelVisible=true
            startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } else {
            android.widget.Toast.makeText(this,"Move stopped. Check the Amazon cart.",android.widget.Toast.LENGTH_LONG).show()
        }
    }
    private fun advance(){
        val m=moving ?: return
        if(panelVisible || getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked){
            done("Stopped.",false);return
        }
        if(SystemClock.elapsedRealtime()>deadline) {
            done("Couldn’t verify "+m.target.name+" in Amazon Now. Check the name, size and availability.")
            return
        }
        if(Build.VERSION.SDK_INT>=33) clearCache()
        val root=rootInActiveWindow
        if(root==null){ handler.postDelayed(tick,350);return }
        if(root.packageName!=AMAZON || currentWindow!=-1 && root.windowId!=currentWindow) {
            done("App changed.",false);return
        }
        currentWindow=root.windowId
        if(icon==null) show()
        icon?.apply {
            textSize=12f
            text="Stop\n"+(m.index+1).coerceAtMost(m.items.size)+"/"+m.items.size
            contentDescription="Stop moving products"
            setCompoundDrawables(null,null,null,null)
            setOnClickListener { done("Stopped by you.") }
        }
        val view=NowWindow(root,m.target,m.candidate)
        val page=view.read()
        // Allow navigation to settle. Never replay a dispatched Add or Increase.
        if(lastStage!=m.stage) { lastStage=m.stage;busy=false }
        if(!busy) {
            busy=true
            handler.postDelayed(tick,320)
            return
        }
        val decision=m.decide(page)
        trace(m,when(decision){
            Decision.Wait -> "wait home="+page.home+" query="+(page.query!=null)+" exact="+page.query.equals(m.target.name,true)+" options="+page.suggestions+" results="+page.results+" matches="+page.matches+" detail="+(page.product!=null)+" add="+page.add+" count="+(page.count!=null)
            is Decision.Act -> decision.op.name
            is Decision.Stop -> "rejected"
            Decision.Complete -> "complete"
        })
        when(val d=decision){
            Decision.Wait -> handler.postDelayed(tick,400)
            Decision.Complete -> done()
            is Decision.Stop -> done(d.reason)
            is Decision.Act -> {

                if(!view.perform(d.op,this,m.previewOnly)){ trace(m,"action failed");done("Amazon did not accept the requested step.");return }
                busy=false
                deadline=SystemClock.elapsedRealtime()+10000
                handler.postDelayed(tick,when(d.op){
                    Op.SUBMIT -> 1900L
                    Op.ADD,Op.MORE,Op.OPEN,Op.CLOSE,Op.BACK -> 1100L
                    else -> 650L
                })
            }
        }
    }

    private fun show() {
        val metrics=resources.displayMetrics
        val p=WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT)
        p.gravity=Gravity.TOP or Gravity.LEFT
        fun position(x:Int,y:Int) {
            p.x=x.coerceIn(0,(metrics.widthPixels-size).coerceAtLeast(0))
            p.y=y.coerceIn(0,(metrics.heightPixels-size*2).coerceAtLeast(0))
        }
        position(data.prefs.getInt("x",metrics.widthPixels-size),data.prefs.getInt("y",metrics.heightPixels/2))
        val v=TextView(this).apply {
            text=data.prefs.getInt("count",0).toString()
            contentDescription="Pocket Cart, "+text+" items"
            setTextColor(Color.WHITE)
            textSize=14f
            gravity=Gravity.CENTER
            background=GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(0xff006754.toInt());setStroke(4,Color.WHITE) }
            val d=getDrawable(R.drawable.bag)!!
            d.setBounds(0,0,size/2,size/2)
            setCompoundDrawables(null,d,null,null)
            setPadding(0,size/14,0,size/12)
            setOnClickListener { open() }
        }
        var sx=0f; var sy=0f; var ox=0; var oy=0; var moved=false
        v.setOnTouchListener { _,e ->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN -> { sx=e.rawX;sy=e.rawY;ox=p.x;oy=p.y;moved=false }
                MotionEvent.ACTION_MOVE -> {
                    val dx=e.rawX-sx; val dy=e.rawY-sy
                    if(abs(dx)+abs(dy)>size/7) moved=true
                    if(moved){ position(ox+dx.toInt(),oy+dy.toInt());wm.updateViewLayout(v,p) }
                }
                MotionEvent.ACTION_UP -> if(moved) data.prefs.edit().putInt("x",p.x).putInt("y",p.y).apply() else v.performClick()
            }
            true
        }
        wm.addView(v,p)
        icon=v
    }
}
