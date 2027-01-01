package local.pocketcart

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

data class Item(val name:String, val pack:String="", val qty:Int=1, val price:Long?=null,
                val id:String="", val link:String="") {
    init { require(name.isNotBlank() && qty in 1..999 && (price ?: 0) in 0..99999999L) }
    fun same(other:Item) = pack.trim().equals(other.pack.trim(),true) &&
        if(id.isNotBlank() || other.id.isNotBlank()) id==other.id
        else name.trim().equals(other.name.trim(),true)
}
class Cart(val items:MutableList<Item> = mutableListOf()) {
    val count get()=items.sumOf { it.qty }
    val total get()=items.sumOf { (it.price ?: 0L)*it.qty }
    val partial get()=items.any { it.price==null }
    fun add(item:Item) {
        val i=items.indexOfFirst { it.same(item) }
        if(i<0) items.add(item) else {
            val old=items[i]
            items[i]=item.copy(qty=old.qty+item.qty,price=item.price?:old.price,link=item.link.ifBlank { old.link })
        }
    }
    fun change(i:Int,delta:Int) {
        val q=items[i].qty+delta
        if(q<=0) items.removeAt(i) else items[i]=items[i].copy(qty=q)
    }
}
fun paise(s:String):Long? = if(s.matches(Regex("""\d{1,6}(\.\d{1,2})?""")))
    BigDecimal(s).movePointRight(2).longValueExact() else null
fun money(p:Long):String = NumberFormat.getCurrencyInstance(Locale("en","IN")).apply {
    if(p%100==0L) minimumFractionDigits=0
}.format(BigDecimal.valueOf(p,2))
fun sharedCount(s:String)=Regex("""shopping cart with (\d+) items?\b""",RegexOption.IGNORE_CASE)
    .find(s)?.groupValues?.get(1)?.toIntOrNull()
fun canBegin(count:Int?,empty:Boolean,address:Boolean)= (count==null || count==0) && empty && address
fun matches(count:Int?,expected:Int,products:Boolean,address:Boolean)=
    (count==null || count==expected) && products && address

const val BLOCK="The shared Amazon cart already contains items. Please wait until it is empty to avoid mixing orders."
data class Scan(val names:List<String> = emptyList(),val pack:String="",val price:String="",val count:Int?=null,
                val occupied:Boolean=false,val home:Boolean=false,val recipient:Recipient=Recipient.UNKNOWN) {
    val blocked get()=occupied || (count?:0)>0
}

enum class Recipient { ALLOWED, OTHER, UNKNOWN }

fun recipientOf(header:String?):Recipient {
    val current=Regex("""^View/Change address\.\s+Currently\s+(.+)$""",RegexOption.IGNORE_CASE)
        .matchEntire(header?.trim().orEmpty())?.groupValues?.get(1) ?: return Recipient.UNKNOWN
    if(Regex("""\bOtherUser\b""",RegexOption.IGNORE_CASE).containsMatchIn(current)) return Recipient.OTHER
    return if(Regex("""^(?:(?:Mrs|Ms|Dr|Miss)\.?\s+)?AllowedUser(?=[\s,.-]|$)""",RegexOption.IGNORE_CASE)
            .containsMatchIn(current)) Recipient.ALLOWED else Recipient.OTHER
}
const val NAME_STOP="Check the recipient in Amazon Now. Only move these items when the delivery name is AllowedUser. Verify the full address too."

fun detail(fields:List<String>):Scan {
    val pack = Regex("""\d+(\.\d+)?\s*(kg|g|ml|l|pcs|pieces|litres?)""",RegexOption.IGNORE_CASE)
    val i=fields.indexOfFirst { pack.matches(it) }
    if(i<1 || !fields[i-1].any { it.isLetter() }) return Scan()
    val amount=fields.getOrNull(i+1)?.takeIf { it.startsWith("₹") }?.drop(1)?.trim()?.replace(",","")
    return Scan(listOf(fields[i-1]),fields[i],amount?.takeIf { paise(it)!=null }.orEmpty())
}

fun Scan.choice(title:String)=Item(title,pack,price=paise(price))

// The observed total can include some or all of the current item, never future rows.
fun transferConflict(items:List<Item>,step:Int,observed:Int?):Boolean {
    if(step !in 0..items.size || items.isEmpty()) return true
    if(observed==null) return false
    val previous=items.take(step).sumOf { it.qty }
    return observed !in previous..(previous+(items.getOrNull(step)?.qty ?: 0))
}
