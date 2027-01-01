package local.pocketcart

import org.junit.Assert.*
import org.junit.Test

class MoveTest {
    private val a=Item("Milk","500 ml",2,3500)
    private val b=Item("Rice","1 kg",1,6900)
    private val items=listOf(a,b)
    private val home=MovePage(home=true,address="View/Change address. Currently AllowedUser, Home")
    private val input=MovePage(query="")
    private fun results(item:Item,count:Int?=null)=MovePage(query=item.name,results=true,matches=1,count=count)
    private fun details(item:Item)=MovePage(product=item.copy(qty=1),add=true)
    private fun runMove()=Move(items,Plan(items,"View/Change address. Currently AllowedUser, Home",0))
    private fun Move.act(page:MovePage,op:Op){ assertEquals(Decision.Act(op),decide(page)) }
    private fun Move.search(item:Item,count:Int?=null) {
        act(home.copy(count=count),Op.SEARCH)
        act(input,Op.TYPE)
        act(MovePage(query=item.name,suggestions=true),Op.SUBMIT)
        if(count!=null && writing) {
            act(results(item,count),Op.CART)
            act(MovePage(count=count,rows=listOf(a)),Op.CLOSE_CART)
        }
        act(results(item,count),Op.OPEN)
    }
    private fun Move.add(item:Item,count:Int){
        act(details(item),Op.ADD)
        assertEquals(Decision.Wait,decide(details(item)))
        act(MovePage(product=item,inCart=true),Op.CLOSE)
        act(results(item,count),Op.CART)
    }
    @Test fun recipientGate() {
        assertEquals(Recipient.ALLOWED,recipientOf("View/Change address. Currently ALLOWEDUSER Example, Home"))
        assertEquals(Recipient.UNKNOWN,recipientOf(null))
        assertEquals(Recipient.OTHER,recipientOf("View/Change address. Currently OtherUser, AllowedUser Road"))
        assertEquals(Recipient.OTHER,recipientOf("View/Change address. Currently AllowedUser and OtherUser"))
        assertEquals(Recipient.OTHER,recipientOf("View/Change address. Currently AllowedUser2"))
        for(label in listOf("View/Change address. Currently OtherUser", "Unknown", "AllowedUser")){
            val m=Move(items,Plan(items,label,0))
            assertEquals(Decision.Stop(NAME_STOP),m.decide(home.copy(address=label)))
            assertFalse(m.written)
        }
    }
    @Test fun entireBatchAndNoCheckout() {
        val m=runMove()
        m.search(a)
        m.add(a,1)
        val one=MovePage(count=1,rows=listOf(a.copy(qty=1)))
        m.act(one,Op.MORE)
        assertEquals(Decision.Wait,m.decide(one))
        m.act(MovePage(count=2,rows=listOf(a)),Op.CLOSE_CART)
        m.act(results(a,2),Op.BACK)
        m.search(b,2)
        m.add(b,3)
        m.act(MovePage(count=3,rows=listOf(b,a)),Op.CLOSE_CART)
        m.act(results(b,3),Op.BACK)
        assertEquals(Decision.Complete,m.decide(home.copy(count=3)))
    }
    @Test fun checkOnlyResolvesPack(){
        val m=Move(listOf(Item("Milk")))
        m.search(a)
        m.act(details(a),Op.CLOSE)
        m.act(results(a),Op.BACK)
        assertEquals(Decision.Complete,m.decide(home))
        assertEquals(a.copy(qty=1),m.checked.single())
        assertFalse(m.written)
    }
    @Test fun existingCartOrChangedLocation(){
        assertTrue(runMove().decide(home.copy(count=1)) is Decision.Stop)
        assertTrue(runMove().decide(home.copy(address="Work")) is Decision.Stop)
        assertEquals(Decision.Wait,runMove().decide(home.copy(address=null)))
    }
    @Test fun ambiguousResult(){
        val m=Move(listOf(a.copy(pack="")))
        m.act(home,Op.SEARCH)
        m.act(input,Op.TYPE)
        m.act(MovePage(query=a.name,suggestions=true),Op.SUBMIT)
        assertTrue(m.decide(results(a).copy(matches=2)) is Decision.Stop)
    }
    @Test fun distinguishesPacks(){
        val m=Move(listOf(a))
        m.act(home,Op.SEARCH)
        m.act(input,Op.TYPE)
        m.act(MovePage(query=a.name,suggestions=true),Op.SUBMIT)
        val result=results(a).copy(matches=2)
        m.act(result,Op.OPEN)
        m.act(details(a.copy(pack="1 L")),Op.CLOSE)
        assertEquals(1,m.candidate)
        m.act(result,Op.OPEN)
        m.act(details(a),Op.CLOSE)
        m.act(result,Op.BACK)
        assertEquals(listOf(a),m.checked)
    }
    @Test fun changedProductOrPrice(){
        for(wrong in listOf(b,a.copy(pack="2 L"),a.copy(price=3600))){
            val m=runMove()
            m.search(a)
            assertTrue(m.decide(details(wrong)) is Decision.Stop)
            assertFalse(m.written)
        }
    }
    @Test fun newSharedItemBeforeAdd(){
        val m=runMove()
        m.search(a)
        assertTrue(m.decide(details(a).copy(count=1)) is Decision.Stop)
        assertFalse(m.written)
    }
    @Test fun sameCountWrongRows(){
        val m=runMove()
        m.search(a)
        m.add(a,1)
        assertTrue(m.decide(MovePage(count=1,rows=listOf(b))) is Decision.Stop)
    }
    @Test fun noBlindRetryOrSubstitution(){
        val m=runMove()
        m.search(a)
        assertEquals(Decision.Wait,m.decide(MovePage()))
        assertTrue(m.decide(MovePage(stockIssue=true)) is Decision.Stop)
        assertFalse(m.written)
    }
    @Test fun occupiedPreviewCannotWrite() {
        val m=Move(listOf(a),previewOnly=true)
        m.search(a,5)
        m.act(details(a),Op.CLOSE)
        m.act(results(a,5),Op.BACK)
        assertEquals(Decision.Complete,m.decide(home.copy(count=5)))
        assertFalse(m.written)
    }
    @Test fun noSecondAddWhenNoUpdate(){
        val m=runMove()
        m.search(a)
        m.act(details(a),Op.ADD)
        repeat(5){ assertEquals(Decision.Wait,m.decide(details(a))) }
    }
    @Test fun locationChangeBeforeSecondProduct(){
        val m=runMove()
        m.search(a)
        m.add(a,1)
        m.act(MovePage(count=1,rows=listOf(a.copy(qty=1))),Op.MORE)
        m.act(MovePage(count=2,rows=listOf(a)),Op.CLOSE_CART)
        m.act(results(a,2),Op.BACK)
        assertTrue(m.decide(home.copy(count=2,address="Elsewhere")) is Decision.Stop)
    }
}
