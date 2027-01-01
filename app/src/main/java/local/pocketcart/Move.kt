package local.pocketcart

/** Only operations supported by the observed Amazon Now UI. No checkout actions. */
enum class Op { SEARCH, TYPE, SUBMIT, OPEN, CLOSE, BACK, ADD, CART, MORE, CLOSE_CART }
enum class Stage { HOME, INPUT, SUGGEST, RESULTS, DETAILS, ADDED, RETURN_RESULTS, ROWS, FINISH_CART, VERIFY, READY, NEXT_PACK }
data class MovePage(
    val home:Boolean=false, val address:String?=null, val count:Int?=null,
    val query:String?=null, val suggestions:Boolean=false, val results:Boolean=false,
    val matches:Int=0, val product:Item?=null, val add:Boolean=false, val inCart:Boolean=false,
    val rows:List<Item>?=null, val stockIssue:Boolean=false
)
data class Plan(val products:List<Item>,val address:String,val created:Long)
sealed class Decision {
    data object Wait:Decision()
    data class Act(val op:Op):Decision()
    data class Stop(val reason:String):Decision()
    data object Complete:Decision()
}

fun sameRows(expected:List<Item>,actual:List<Item>)=expected.size==actual.size &&
    expected.all { item -> actual.count { it.same(item) && it.qty==item.qty && (item.qty>1 || it.price==item.price) }==1 }

class Move(val items:List<Item>,val plan:Plan?=null,val previewOnly:Boolean=false) {
    val writing get()=plan!=null && !previewOnly
    var stage=Stage.HOME
        private set
    var index=0
        private set
    var written=false
        private set
    val checked=mutableListOf<Item>()
    var location=plan?.address
        private set
    var candidate=0
        private set
    private var options=0
    private var matchedIndex=-1
    private var resolved:Item?=null
    private var selecting=false
    private var units=0
    private var baseline:Int?=null
    private var first=true
    val target get()=items[index.coerceAtMost(items.lastIndex)]
    init {
        require(items.isNotEmpty())
        require(plan==null || plan.products==items)
    }
    private fun go(next:Stage,op:Op):Decision {
        stage=next
        if(op==Op.ADD || op==Op.MORE) {
            check(writing)
            written=true
            units++
        }
        return Decision.Act(op)
    }
    private fun mismatch()=Decision.Stop("The shared cart changed. Check the items in Amazon before doing anything else.")
    private fun validCount(count:Int?,expected:Int):Boolean =
        if(previewOnly) count==baseline else if(expected==0) count==null || count==0 else count==expected
    fun decide(p:MovePage):Decision {
        val before=if(writing) items.take(index).sumOf { it.qty } else 0
        if(p.stockIssue) return Decision.Stop("An item is unavailable. Check the product and pack in Amazon Now.")
        if(p.address!=null && location!=null && location!=p.address) return Decision.Stop("Delivery location changed. Check availability and start again.")
        if(stage!=Stage.HOME && !previewOnly && p.count!=null && p.count !in before..(before+units)) return mismatch()
        when(stage){
            Stage.HOME -> {
                if(!p.home || p.address.isNullOrBlank()) return Decision.Wait
                if(!previewOnly && recipientOf(p.address)!=Recipient.ALLOWED) return Decision.Stop(NAME_STOP)
                if(first){ baseline=p.count;first=false }
                if(!validCount(p.count,before)) return if(before==0) Decision.Stop(BLOCK) else mismatch()
                location=p.address
                if(index==items.size) return Decision.Complete
                candidate=0
                options=0
                matchedIndex=-1
                resolved=null
                selecting=false
                return go(Stage.INPUT,Op.SEARCH)
            }
            Stage.FINISH_CART -> {
                if(!p.results || !p.query.equals(target.name,true)) return Decision.Wait
                if(!validCount(p.count,before+units)) return mismatch()
                index++
                units=0
                return go(Stage.HOME,Op.BACK)
            }
            Stage.VERIFY -> {
                val rows=p.rows ?: return Decision.Wait
                if(!sameRows(items.take(index),rows) || p.count!=before) return mismatch()
                return go(Stage.READY,Op.CLOSE_CART)
            }
            Stage.INPUT -> {
                if(p.query==null || p.home) return Decision.Wait
                if(p.query.isNotEmpty()) return Decision.Stop("Amazon search already contains text. Return to Amazon Now home.")
                return go(Stage.SUGGEST,Op.TYPE)
            }
            Stage.SUGGEST -> {
                if(!p.query.equals(target.name,true) || !p.suggestions) return Decision.Wait
                return go(Stage.RESULTS,Op.SUBMIT)
            }
            Stage.RESULTS,Stage.READY -> {
                if(!p.results || !p.query.equals(target.name,true) || p.matches==0) return Decision.Wait
                if(p.matches>1 && (target.pack.isBlank() || p.matches>5))
                    return Decision.Stop("More than one match for "+target.name+". Choose the exact pack manually.")
                options=p.matches
                if(!validCount(p.count,before)) return mismatch()
                if(stage==Stage.RESULTS && before>0) return go(Stage.VERIFY,Op.CART)
                return go(Stage.DETAILS,Op.OPEN)
            }
            Stage.NEXT_PACK -> {
                if(!p.results || !p.query.equals(target.name,true) || p.matches!=options) return Decision.Wait
                if(!validCount(p.count,before)) return mismatch()
                if(candidate<options) return go(Stage.DETAILS,Op.OPEN)
                val only=resolved ?: return Decision.Stop("No matching pack for "+target.name+".")
                if(writing){
                    candidate=matchedIndex
                    selecting=true
                    return go(Stage.DETAILS,Op.OPEN)
                }
                if(checked.any { it.same(only) }) return Decision.Stop("Combine duplicate products before moving.")
                checked.add(only)
                index++
                return go(Stage.HOME,Op.BACK)
            }
            Stage.DETAILS -> {
                val product=p.product ?: return Decision.Wait
                if((!p.add && !p.inCart) || product.price==null || product.pack.isBlank()) return Decision.Wait
                if(options>1 && !selecting) {
                    if(!product.name.equals(target.name,true)) return Decision.Stop("The product changed.")
                    if(product.pack.equals(target.pack,true)) {
                        if(resolved!=null) return Decision.Stop("Two listings match the same pack. Please choose manually.")
                        if(target.price!=null && target.price!=product.price) return Decision.Stop("The product price changed.")
                        if(p.inCart && !previewOnly) return mismatch()
                        matchedIndex=candidate
                        resolved=product.copy(qty=target.qty)
                    }
                    candidate++
                    return go(Stage.NEXT_PACK,Op.CLOSE)
                }
                if(p.inCart && !previewOnly) return mismatch()
                if(!product.name.equals(target.name,true) ||
                    target.pack.isNotBlank() && !product.pack.equals(target.pack,true) ||
                    target.price!=null && product.price!=target.price || target.id.isNotBlank())
                    return Decision.Stop("Name, pack or price changed for "+target.name+". Check it in Amazon Now.")
                if(writing) return go(Stage.ADDED,Op.ADD)
                if(checked.any { it.same(product) }) return Decision.Stop("Two entries match the same pack. Combine them before moving.")
                checked.add(product.copy(qty=target.qty))
                return go(Stage.RETURN_RESULTS,Op.CLOSE)
            }
            Stage.ADDED -> {
                if(!p.inCart || p.add) return Decision.Wait
                if(p.product?.same(target)!=true) return mismatch()
                return go(Stage.RETURN_RESULTS,Op.CLOSE)
            }
            Stage.RETURN_RESULTS -> {
                if(!p.results || !p.query.equals(target.name,true)) return Decision.Wait
                if(!validCount(p.count,before+units)) return if(writing && p.count==before) Decision.Wait else mismatch()
                if(writing) return go(Stage.ROWS,Op.CART)
                index++
                return go(Stage.HOME,Op.BACK)
            }
            Stage.ROWS -> {
                val rows=p.rows ?: return Decision.Wait
                val expected=items.take(index)+target.copy(qty=units)
                if(!sameRows(expected,rows) || p.count!=before+units) {
                    if(units>1 && p.count==before+units-1 &&
                        sameRows(items.take(index)+target.copy(qty=units-1),rows)) return Decision.Wait
                    return mismatch()
                }
                if(units<target.qty) return go(Stage.ROWS,Op.MORE)
                return go(Stage.FINISH_CART,Op.CLOSE_CART)
            }
        }
    }
}
