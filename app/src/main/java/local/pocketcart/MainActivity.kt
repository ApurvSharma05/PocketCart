package local.pocketcart

import android.app.*
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.*
import android.widget.*

class MainActivity:Activity() {
    private val store by lazy { Store(this) }
    private val cart by lazy { store.read() }
    private var scan=Scan()
    private var savedOnly=false
    private var listView:ScrollView?=null
    private val green=Color.rgb(0,100,81)
    private val ink=Color.rgb(25,45,43)
    private val mist=Color.rgb(235,244,239)
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun box(horizontal:Boolean=false)=LinearLayout(this).apply {
        orientation=if(horizontal) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity=Gravity.CENTER_VERTICAL
    }
    private fun rounded(color:Int,r:Int=16)=GradientDrawable().apply { setColor(color);cornerRadius=dp(r).toFloat() }
    private fun LinearLayout.put(v:View,weight:Float=0f,top:Int=0) {
        val w=if(orientation==LinearLayout.VERTICAL) -1 else if(weight>0) 0 else -2
        addView(v,LinearLayout.LayoutParams(w,-2,weight).apply { topMargin=dp(top) })
    }
    private fun label(s:String,size:Int=15,bold:Boolean=false,color:Int=ink)=TextView(this).apply {
        text=s;textSize=size.toFloat();setTextColor(color)
        if(bold) typeface=Typeface.DEFAULT_BOLD
        setPadding(0,dp(3),0,dp(3))
    }
    private fun button(s:String,primary:Boolean=false,action:()->Unit)=Button(this).apply {
        text=s;isAllCaps=false;textSize=17f;minWidth=dp(48);minimumWidth=dp(48);minimumHeight=dp(52)
        setTextColor(if(primary) Color.WHITE else green)
        background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x30000000),rounded(if(primary) green else mist),null)
        setPadding(dp(10),dp(6),dp(10),dp(6))
        setOnClickListener { action() }
    }
    private fun form()=box().apply { setPadding(dp(22),dp(10),dp(22),dp(12)) }
    private fun LinearLayout.field(title:String,value:String="",kind:Int=InputType.TYPE_CLASS_TEXT):EditText {
        put(label(title,13,true,green),top=6)
        return EditText(this@MainActivity).apply {
            inputType=kind;setSingleLine();setText(value);textSize=17f;filters=arrayOf(InputFilter.LengthFilter(200))
            minimumHeight=dp(48);contentDescription=title
        }.also { put(it) }
    }
    private fun dialog(title:String,layout:View,ok:String,save:()->Boolean) {
        val d=AlertDialog.Builder(this).setTitle(title).setView(ScrollView(this).apply { addView(layout) })
            .setNegativeButton("Cancel",null).setPositiveButton(ok,null).show()
        d.getButton(-1).setOnClickListener { if(save()) d.dismiss() }
    }
    private fun warn(s:String) { AlertDialog.Builder(this).setTitle("Pause checkout").setMessage(s).setPositiveButton("OK",null).show() }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE)
        scan=Bubble.pending ?: Scan()
        Bubble.pending=null
        render()
        val prepared=Bubble.ready
        Bubble.ready=null
        if(prepared!=null) approve(prepared)
        Bubble.result?.let { message ->
            Bubble.result=null
            AlertDialog.Builder(this).setTitle(if(store.guide) "Review your order" else if(message.startsWith("All products matched")) "Products found" else "Move stopped")
                .setMessage(message).setPositiveButton("OK",null).show()
        }
        if(state==null && intent.action==Intent.ACTION_SEND) {
            val shared=intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().take(2500)
            val url=Regex("""https://(?:[a-zA-Z0-9-]+\.)*(?:amazon\.in|amzn\.in)/\S+""").find(shared)?.value.orEmpty()
            entry(shared.substringBefore("https://").trim().take(150),url)
        }
    }
    override fun onResume() {
        super.onResume()
        Bubble.panel(true)
        val current=store.read()
        if(current.items!=cart.items) {
            cart.items.clear()
            cart.items.addAll(current.items)
            render()
        }
    }
    override fun onPause() {
        Bubble.panel(false)
        super.onPause()
    }
    private fun render(keepPosition:Boolean=false) {
        val offset=if(keepPosition) listView?.scrollY ?: 0 else 0
        if(cart.count==0) savedOnly=false
        val root=FrameLayout(this)
        root.fitsSystemWindows=true
        root.setOnClickListener { finish() }
        val panel=box().apply {
            isClickable=true
            background=rounded(Color.rgb(248,249,246),24)
            setPadding(dp(16),dp(12),dp(16),dp(42))
        }
        val head=box(true)
        head.put(label("Pocket Cart",25,true),1f)
        head.put(button("Close"){ finish() })
        panel.put(head)
        val content=box()
        val scroller=ScrollView(this).apply { addView(content) }
        listView=scroller
        panel.addView(scroller,LinearLayout.LayoutParams(-1,0,1f))
        if(scan.recipient==Recipient.OTHER) {
            content.put(label("Wrong recipient. Select AllowedUser in Amazon Now before moving items.",16,true,Color.rgb(150,60,25)),top=8)
        }
        if(store.guide) guide(content) else {
            if(scan.blocked) content.put(label("Amazon has items. You can still add to Pocket Cart.",16,true,green),top=8)
            val choices=if(savedOnly) emptyList() else scan.names.map { scan.choice(it) }
            if(choices.isNotEmpty()){
                content.put(label("Add to Pocket Cart",20,true),top=10)
                if(scan.pack.isBlank()) content.put(label("For a specific size, open the product in Amazon first.",15))
                choices.forEach { item ->
                    val index=cart.items.indexOfFirst { it.same(item) }
                    content.put(product(if(index<0) item else cart.items[index],index),top=8)
                }
            }
            val others=cart.items.filter { row->choices.none { it.same(row) } }
            if(others.isNotEmpty()) content.put(label(if(savedOnly || choices.isEmpty()) "My items" else "Also in my cart",20,true),top=14)
            others.forEach { item -> content.put(product(item,cart.items.indexOf(item)),top=8) }
            if(cart.count==0 && choices.isEmpty()){
                content.put(label("Your cart is empty",21,true),top=16)
                content.put(label("Open a product in Amazon Now and tap the green cart. Or type its name here.",17))
            }
            content.put(button(if(choices.isEmpty()) "+ Add product" else "+ Type a product name",cart.count==0 && choices.isEmpty()){ entry() },top=14)
            content.put(button(if(store.address.isBlank()) "Set my address" else "My address  ·  "+store.address){ address() }.apply {
                maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
            },top=10)
            content.put(button("Floating cart settings"){ access() },top=10)
            if(cart.count>0){
                val summary=if(cart.partial && cart.total==0L) "" else "   ·   "+money(cart.total)+" estimated"
                panel.put(label(cart.count.toString()+(if(cart.count==1) " item" else " items")+summary,17,true),top=8)
                if(cart.partial && cart.total>0L) panel.put(label("Items without prices are excluded",14))
                if(scan.names.isNotEmpty()) panel.put(button(if(savedOnly) "Show Amazon products" else "View my cart"){
                    savedOnly=!savedOnly
                    render()
                },top=6)
                panel.put(button("Move to Amazon",!scan.blocked){ checkout() },top=8)
            }
        }
        root.addView(panel,FrameLayout.LayoutParams(-1,-1,Gravity.BOTTOM).apply { topMargin=dp(46) })
        setContentView(root)
        if(offset>0) scroller.post { scroller.scrollTo(0,offset) }
    }
    private fun product(item:Item,index:Int):LinearLayout {
        val card=box().apply { background=rounded(Color.WHITE);setPadding(dp(12),dp(10),dp(12),dp(10)) }
        card.put(label(item.name,18,true))
        val specs=listOf(item.pack,item.price?.let { money(it)+" each" }.orEmpty()).filter { it.isNotBlank() }
        if(specs.isNotEmpty()) card.put(label(specs.joinToString("  ·  "),16))
        if(item.link.isNotBlank()) card.put(label(item.link,13,false,green).apply { setTextIsSelectable(true);maxLines=2 })
        val row=box(true)
        if(index<0){
            row.put(button("Edit details"){ entry(item.name) },1f)
            row.addView(View(this),dp(8),1)
            row.put(button("+ Add",true){
                cart.add(item)
                store.save(cart)
                render(true)
            }.apply { contentDescription="Add "+item.name+" to Pocket Cart" },1f)
        } else {
            row.put(button("−"){ change(index,-1) }.apply { contentDescription="Decrease "+item.name })
            row.put(label(item.qty.toString(),20,true).apply { gravity=Gravity.CENTER },1f)
            row.put(button("+",true){ change(index,1) }.apply { contentDescription="Increase "+item.name;isEnabled=item.qty<999 })
            row.addView(View(this),dp(10),1)
            row.put(button("Remove"){ change(index,-item.qty) })
        }
        card.put(row,top=8)
        return card
    }
    private fun change(i:Int,delta:Int) {
        cart.change(i,delta)
        store.save(cart)
        render(true)
    }
    private fun address(continueMove:Boolean=false) {
        val f=form()
        f.put(label("Recipient: AllowedUser. Save a short address label on this phone. Check the full address in Amazon before ordering."))
        val a=f.field("Preferred label",store.address)
        dialog("Delivery address",f,"Save"){
            store.address=a.text.toString().trim()
            render()
            if(continueMove && store.address.isNotBlank()) checkout()
            true
        }
    }
    private fun entry(title:String="",link:String="") {
        val f=form()
        val detected=title.isNotEmpty() && title in scan.names
        if(title.isNotEmpty()) f.put(label("Check the name, pack and current price before saving."))
        val name=f.field("Product name",title)
        val pack=f.field("Pack or variant",if(detected) scan.pack else "")
        val qty=f.field("Quantity","1",InputType.TYPE_CLASS_NUMBER)
        val price=f.field("Unit price in ₹",if(detected) scan.price else "",InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        if(link.isNotEmpty()) f.put(label(link,12))
        dialog("Add to my cart",f,"Save"){
            val q=qty.text.toString().toIntOrNull()?:0
            val p=price.text.toString().trim()
            if(name.text.isBlank()){ name.error="Enter a product";false }
            else if(q !in 1..999){ qty.error="Use 1–999";false }
            else if(p.isNotEmpty() && paise(p)==null){ price.error="Use up to 6 digits and 2 decimals";false }
            else {
                val item=Item(name.text.toString().trim(),pack.text.toString().trim(),q,paise(p),link=link)
                if(runCatching { cart.add(item) }.isFailure){ qty.error="Maximum combined quantity is 999";false }
                else { store.save(cart);render();true }
            }
        }
    }
    private fun access(){
        AlertDialog.Builder(this).setTitle("Optional floating cart")
            .setMessage("Enable Pocket Cart in Accessibility to show a draggable button on recognized Amazon Now pages. It checks screen labels and reads product suggestions on tap. After you request a move, it searches Amazon Now. Only Add all authorizes Add and quantity increases. It cannot place orders. Disable it there at any time.")
            .setPositiveButton("Open settings"){_,_->startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}
            .setNegativeButton("Cancel",null).show()
    }
    private fun LinearLayout.check(s:String)=CheckBox(this@MainActivity).apply {
        text=s;minimumHeight=dp(52);setTextColor(ink)
    }.also { put(it) }
    private fun amazon(copy:String?=null) {
        val launch=packageManager.getLaunchIntentForPackage("in.amazon.mShop.android.shopping")
        if(launch==null){ warn("Open Amazon Now on this phone.");return }
        if(copy!=null){
            getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("Product",copy))
            Toast.makeText(this,"Paste into Amazon Now search",Toast.LENGTH_SHORT).show()
        }
        if(scan.names.isEmpty() && scan.count==null && !scan.occupied) startActivity(launch)
        finish()
    }
    private fun approve(plan:Plan) {
        if(recipientOf(plan.address)!=Recipient.ALLOWED){ warn(NAME_STOP);return }
        val f=form()
        f.put(label("AllowedUser  ·  "+store.address,18,true))
        f.put(label("Check every size and price. Amazon will receive these items.",16))
        plan.products.forEach { item ->
            f.put(label(item.qty.toString()+" × "+item.name,17,true),top=10)
            f.put(label(item.pack+"   ·   "+money(requireNotNull(item.price))+" each"))
        }
        val empty=f.check("I checked Amazon Now. The shared cart is empty.")
        val address=f.check("The recipient is AllowedUser. The address and all packs are correct.")
        dialog("Ready to add",f,"Add all to Amazon"){
            if(!empty.isChecked || !address.isChecked){
                warn("Check the empty cart, address and pack sizes before adding anything.")
                false
            } else if(plan.products.size!=cart.items.size || plan.products.zip(cart.items).any { (a,b) ->
                    a.name!=b.name || a.qty!=b.qty || b.pack.isNotEmpty() && b.pack!=a.pack
                } || Bubble.active?.begin(Move(plan.products,plan))!=true){
                warn("Reopen Pocket Cart from Amazon Now and check products again.")
                false
            } else {
                cart.items.clear()
                cart.items.addAll(plan.products)
                store.save(cart)
                finish()
                true
            }
        }
    }
    private fun checkout(){
        if(scan.blocked){
            AlertDialog.Builder(this).setTitle("Your list is saved")
                .setMessage(BLOCK+"\n\nAlready empty? Go back to Amazon Now and tap the green cart again.")
                .setPositiveButton("Back to Amazon"){_,_->amazon()}
                .setNegativeButton("Keep shopping",null)
                .apply {
                    if(scan.home && Bubble.active!=null) setNeutralButton("Check matches only"){_,_->
                        if(Bubble.active?.begin(Move(cart.items.toList(),previewOnly=true))==true) finish()
                    }
                }.show()
            return
        }
        if(scan.recipient==Recipient.OTHER || (scan.home && scan.recipient!=Recipient.ALLOWED)){
            warn(NAME_STOP)
            return
        }
        if(store.address.isBlank()){ address(true);return }
        if(scan.home && Bubble.active!=null){
            AlertDialog.Builder(this).setTitle("Move to Amazon")
                .setMessage("Pocket Cart will search for each product, then show you the sizes and prices. After you tap Add all, it will press Add and + for you. Keep Amazon open. Tap Stop at any time. You place the order yourself.")
                .setPositiveButton("Check products"){_,_->
                    if(Bubble.active?.begin(Move(cart.items.toList()))==true) finish()
                    else warn("Open the green cart from Amazon Now home and try again.")
                }.setNeutralButton("Manual"){_,_->manualMove()}.setNegativeButton("Cancel",null).show()
            return
        }
        AlertDialog.Builder(this).setTitle("Open Amazon Now home")
            .setMessage("For automatic adding, tap the green cart on the Amazon Now home screen. You can also use the manual list.")
            .setPositiveButton("Open Amazon"){_,_->amazon()}
            .setNeutralButton("Manual"){_,_->manualMove()}.setNegativeButton("Cancel",null).show()
    }
    private fun manualMove(){
        val f=form()
        f.put(label("Deliver to  ·  "+store.address,18,true))
        f.put(label("You’ll add one product at a time in Amazon. Check these first.",17))
        val empty=f.check("I checked. Amazon’s cart is empty.")
        val addr=f.check("The recipient is AllowedUser. The address is right and items are available.")
        f.put(button("Check in Amazon"){ amazon() },top=8)
        dialog("Move to Amazon",f,"Start"){
            if(!canBegin(scan.count,empty.isChecked,addr.isChecked)){
                warn(if(!empty.isChecked) BLOCK else "Check your address in Amazon. If it changed, check each item is still available.")
                false
            } else { store.step=0;scan=Scan();render();true }
        }
    }
    private fun guide(v:LinearLayout) {
        val step=store.step
        val rows=cart.items
        v.put(label("Move to Amazon",22,true),top=12)
        if(scan.recipient==Recipient.OTHER){
            v.put(button("Stop and keep my list"){ stopGuide() },top=12)
            return
        }
        v.put(label("Deliver to  ·  "+store.address,16,true,green))
        if(transferConflict(rows,step,scan.count)){
            v.put(label("Stop. The Amazon cart doesn’t match your list. Check for other items before continuing.",18,true,Color.rgb(156,50,24)),top=12)
            v.put(button("Stop and keep my list"){ stopGuide() },top=12)
            return
        }
        if(step<rows.size){
            val item=rows[step]
            val card=form().apply { background=rounded(Color.WHITE) }
            card.put(label("Item "+(step+1)+" of "+rows.size,16,true,green))
            card.put(label(item.name,22,true))
            card.put(label(listOf(item.pack,"Quantity "+item.qty).filter { it.isNotBlank() }.joinToString("  ·  "),18,true))
            card.put(label("Find it in Amazon Now. Check the size, tap Add and set the quantity. Tap the green cart to come back.",16),top=8)
            card.put(button("Copy name and open Amazon",true){ amazon((item.name+" "+item.pack).trim()) },top=12)
            card.put(button("I added this item"){
                val expected=rows.take(step+1).sumOf { it.qty }
                val check=form()
                check.put(label("Amazon should now have "+expected+(if(expected==1) " item." else " items."),18,true))
                rows.take(step+1).forEach { check.put(label(it.qty.toString()+" × "+it.name+" "+it.pack,16)) }
                val exact=check.check("Only these items, sizes and quantities are in Amazon.")
                dialog("Check Amazon’s cart",check,"Next"){
                    if(!exact.isChecked || (scan.count!=null && scan.count!=expected)){
                        stopGuide()
                    } else {
                        store.step=step+1
                        scan=Scan()
                        render()
                    }
                    true
                }
            },top=10)
            v.put(card,top=12)
        } else {
            v.put(label("Check your order",20,true),top=14)
            rows.forEach { v.put(label(it.qty.toString()+" × "+it.name+" "+it.pack,17)) }
            v.put(button("Review before ordering",true){ review() },top=12)
            v.put(button("I placed the order"){ confirmOrder() },top=10)
        }
        v.put(button("Something changed • Stop"){ stopGuide() },top=12)
        v.put(button("Back to my list"){ store.step=-1;render() },top=10)
    }
    private fun stopGuide(){
        store.step=-1
        render()
        warn("Leave the shared items untouched. Check the address and availability. Start again only when Amazon’s cart is empty.")
    }
    private fun review(){
        val f=form()
        f.put(label("Delivery  ·  "+store.address,16,true))
        val checks=cart.items.map { f.check(it.qty.toString()+" × "+it.name+" "+it.pack) }
        val exact=f.check("No unexpected products or quantity changes")
        val addr=f.check("I checked the recipient is AllowedUser, the full address is correct and the items are available.")
        dialog("Compare with Amazon",f,"Review"){
            if(!matches(scan.count,cart.count,exact.isChecked && checks.all { it.isChecked },addr.isChecked)) stopGuide()
            else AlertDialog.Builder(this).setTitle("Finish manually in Amazon")
                .setMessage("Before you place the order, check the name is AllowedUser, not OtherUser. Verify the full address and cart again. Stop if anything changed.")
                .setPositiveButton("Open Amazon"){_,_->amazon()}.show()
            true
        }
    }
    private fun confirmOrder(){
        AlertDialog.Builder(this).setTitle("Clear your local list?")
            .setMessage("Only clear if you confirmed the order in Amazon. This cannot change the Amazon cart.")
            .setPositiveButton("Clear local cart"){_,_->cart.items.clear();store.save(cart);render()}
            .setNegativeButton("Keep list"){_,_->store.step=-1;render()}.show()
    }
}
