package local.pocketcart

import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo as Node

/** A single read of Amazon's current window. Never retain Android nodes across steps. */
internal class NowWindow(private val root:Node,private val target:Item,private val candidate:Int) {
    private val nodes=root.walk(900)
    private val visible=nodes.filter { it.isVisibleToUser && !it.isPassword }
    private val buttons=visible.filter { it.className=="android.widget.Button" }
    private val actions=mutableMapOf<Op,Node>()
    private fun button(s:String)=buttons.singleOrNull { it.label().equals(s,true) && it.isClickable && it.isEnabled }
    private fun bind(op:Op,n:Node?){ if(n!=null) actions[op]=n }
    private fun row(plus:Node):Item? {
        val group=plus.parent?.parent?.parent ?: return null
        val fields=group.walk(36).filter { it.isVisibleToUser && it.label().isNotEmpty() }
        if(fields.count { it.label()=="Increase quantity" }!=1) return null
        val pos=fields.indexOfFirst { it.label()=="Decrease quantity" }
        if(pos!=2 || fields.getOrNull(4)?.label()!="Increase quantity") return null
        val q=fields[3].label().toIntOrNull() ?: return null
        val price=fields.getOrNull(5)?.label()?.takeIf { it.startsWith("₹") }?.drop(1)?.trim()?.replace(",","")?.let(::paise)
        return Item(fields[0].label(),fields[1].label(),q,price)
    }
    fun read():MovePage {
        require(root.packageName==AMAZON && nodes.size<900 && nodes.none { it.isPassword })
        val sheet=button("Close bottom sheet") ?: buttons.lastOrNull { it.label()=="Close bottom sheet" && it.isClickable }
        val logo=nodes.take(64).any { it.label()==LOGO }
        require(logo || sheet!=null)
        val texts=visible.filter { it.className=="android.widget.TextView" }.map { it.label() }
        val danger=Regex("""\b(password|otp|payment|sign in|pay now|place order|checkout|card number)\b""",RegexOption.IGNORE_CASE)
        require(visible.none { it.className!="android.widget.EditText" && danger.containsMatchIn(it.label()) })
        val cart=buttons.singleOrNull { it.label().startsWith("Click to open bottomsheet to view shopping cart with ") }
        val close=buttons.singleOrNull { it.label().startsWith("Click to close bottomsheet for shopping cart with ") }
        val count=(cart?:close)?.label()?.let(::sharedCount)
        require((cart==null && close==null) || count!=null)
        if(close!=null){
            val plus=buttons.filter { it.label()=="Increase quantity" }
            val rows=plus.map { row(it) ?: return MovePage() }
            if(texts.any { it.contains("out of stock",true) } || button("Remove")!=null) return MovePage(stockIssue=true)
            if(rows.isEmpty() || count!=rows.sumOf { it.qty }) return MovePage()
            bind(Op.CLOSE_CART,close)
            bind(Op.MORE,plus.filterIndexed { i,_ -> rows[i].same(target) }.singleOrNull())
            return MovePage(count=count,rows=rows)
        }
        if(sheet!=null){
            if(button("Share product")==null) return MovePage()
            val info=detail(texts)
            val product=info.names.singleOrNull()?.let { info.choice(it) }
            val add=button("Add to Cart")
            bind(Op.ADD,add)
            bind(Op.CLOSE,sheet)
            return MovePage(product=product,add=add!=null,
                inCart=button("Decrease quantity")!=null && button("Increase quantity")!=null,
                stockIssue=texts.any { it.equals("Out of stock",true) })
        }
        require(logo)
        val editor=visible.singleOrNull { it.className=="android.widget.EditText" && it.isEnabled }
        val back=button("Go back to previous page")
        val addr=nodes.take(55).singleOrNull { it.className=="android.widget.Button" && it.label().startsWith("View/Change") }?.label()
        val home=back==null && addr!=null && editor!=null && editor.label().isBlank()
        val query=if(back!=null) editor?.text?.toString().orEmpty() else null
        val submit=button("Show all results for "+target.name)
        val found=buttons.filter { it.label().equals(DETAILS+target.name,true) }
        val results=back!=null && editor?.isFocused==false && texts.any { it.equals("Showing results for '"+target.name+"'",true) }
        if(home) bind(Op.SEARCH,editor)
        if(back!=null && editor?.isFocused==true) bind(Op.TYPE,editor)
        bind(Op.SUBMIT,submit)
        bind(Op.OPEN,found.getOrNull(candidate))
        bind(Op.CART,cart)
        bind(Op.BACK,back)
        return MovePage(home=home,address=addr,count=count,query=query,suggestions=submit!=null,
            results=results,matches=found.size)
    }
    // Some Amazon WebViews acknowledge ACTION_CLICK without opening search.
    // A gesture is never used for a cart action.
    fun tapSearch(service:android.accessibilityservice.AccessibilityService):Boolean {
        val e=actions[Op.SEARCH] ?: return false
        if(!e.refresh() || e.packageName!=AMAZON || e.className!="android.widget.EditText" ||
            !e.isVisibleToUser || !e.isEnabled || e.isPassword || e.label().isNotBlank() ||
            e.parent?.className!="android.widget.SearchView" || e.windowId!=root.windowId) return false
        val bounds=android.graphics.Rect()
        e.getBoundsInScreen(bounds)
        val display=service.resources.displayMetrics
        if(bounds.width()<display.widthPixels/2 || bounds.height()<10 || bounds.top<0 ||
            bounds.bottom>display.heightPixels/2 || bounds.left<0 || bounds.right>display.widthPixels) return false
        val path=android.graphics.Path().apply { moveTo(bounds.exactCenterX(),bounds.exactCenterY()) }
        val stroke=android.accessibilityservice.GestureDescription.StrokeDescription(path,0,65)
        return service.dispatchGesture(android.accessibilityservice.GestureDescription.Builder()
            .addStroke(stroke).build(),null,null)
    }
    fun perform(op:Op,service:android.accessibilityservice.AccessibilityService,preview:Boolean):Boolean {
        if(preview && op in setOf(Op.ADD,Op.MORE,Op.CART,Op.CLOSE_CART)) return false
        fun reject(reason:String):Boolean {
            if(preview) android.util.Log.d("PocketPreview","Rejected "+op+" "+reason)
            return false
        }
        val n=actions[op] ?: return reject("absent")
        val label=n.label()
        if(!n.refresh()) return reject("expired")
        if(n.packageName!=AMAZON || n.windowId!=root.windowId ||
            n.isPassword || !n.isVisibleToUser || !n.isEnabled || n.label()!=label) return reject("changed")
        if(op==Op.CLOSE || op==Op.BACK) {
            return service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        }
        if(op==Op.SEARCH) return tapSearch(service)
        if(op==Op.OPEN && label.equals(DETAILS+target.name,true)) {
            // Only the top of an exact product card opens its image. Avoid its lower Add area.
            val rect=android.graphics.Rect()
            n.getBoundsInScreen(rect)
            val dm=service.resources.displayMetrics
            if(rect.width()<dm.widthPixels/5 || rect.height()<rect.width() ||
                rect.top<0 || rect.top+rect.width()/3>dm.heightPixels*0.72) return reject("clipped "+rect)
            val path=android.graphics.Path().apply { moveTo(rect.exactCenterX(),rect.top+rect.width()/3f) }
            val stroke=android.accessibilityservice.GestureDescription.StrokeDescription(path,0,65)
            return service.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(),null,null)
        }
        if(op==Op.SUBMIT && label.equals("Show all results for "+target.name,true)) {
            val bounds=android.graphics.Rect()
            n.getBoundsInScreen(bounds)
            if(bounds.width()<service.resources.displayMetrics.widthPixels/2 || bounds.height()<24) return false
            val path=android.graphics.Path().apply { moveTo(bounds.exactCenterX(),bounds.exactCenterY()) }
            val stroke=android.accessibilityservice.GestureDescription.StrokeDescription(path,0,65)
            return service.dispatchGesture(android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build(),null,null)
        }
        if(op==Op.TYPE) {
            if(n.className!="android.widget.EditText" || !n.isFocused || label.isNotEmpty()) return false
            val args=Bundle().apply { putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,target.name) }
            return n.performAction(Node.ACTION_SET_TEXT,args)
        }
        return n.isClickable && n.performAction(Node.ACTION_CLICK)
    }
}
