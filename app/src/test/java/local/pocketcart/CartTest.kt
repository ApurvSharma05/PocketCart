package local.pocketcart
import org.junit.Test
import org.junit.Assert.*

class CartTest {
    val milk = Item("Milk","1 L",1,5250)
    @Test fun addAndMerge() {
        val c=Cart()
        c.add(milk)
        assertEquals(1,c.count)
        c.add(milk.copy(name=" milk "))
        assertEquals(2,c.items.single().qty)
        assertEquals(10500L,c.total)
    }
    @Test fun packsAndIds() {
        val c=Cart()
        listOf(milk,milk.copy(pack="500 ml"),milk.copy(id="X"),milk.copy(id="Y")).forEach(c::add)
        assertEquals(4,c.items.size)
    }
    @Test fun editAndRemove() {
        val c=Cart()
        c.add(milk)
        c.change(0,1)
        c.change(0,-1)
        assertEquals(1,c.count)
        c.change(0,-1)
        assertEquals(0,c.count)
    }
    @Test fun missingPrice() {
        val c=Cart()
        c.add(Item("Rice"))
        c.add(milk)
        assertTrue(c.partial)
        assertEquals(5250L,c.total)
    }
    @Test fun decimal() {
        assertEquals(105L,paise("1.05"))
        assertNull(paise("-1"))
        assertNull(paise("0.001"))
    }
    @Test fun sharedCart() {
        assertEquals(2,sharedCount("Click to open bottomsheet to view shopping cart with 2 items and total payable ₹123"))
        assertNull(sharedCount("Cart"))
        assertFalse(canBegin(1,true,true))
        assertFalse(canBegin(null,false,true))
        assertFalse(canBegin(null,true,false))
        assertTrue(canBegin(null,true,true))
    }
    @Test fun finalReview() {
        assertFalse(matches(3,2,true,true))
        assertFalse(matches(2,2,false,true))
        assertFalse(matches(null,2,true,false))
        assertTrue(matches(null,2,true,true))
    }
    @Test fun occupiedDetails() {
        assertTrue(Scan(occupied=true).blocked)
        assertTrue(Scan(count=2).blocked)
        assertFalse(Scan().blocked)
    }
    @Test fun detailCandidate() {
        assertEquals(Scan(listOf("Sample paneer"),"200 g","95"),detail(listOf("Sample paneer","200 g","₹95","₹100")))
        assertEquals(Scan(),detail(listOf("₹95","200 g")))
        assertEquals(Scan(),detail(emptyList()))
        assertEquals("",detail(listOf("Rice","5 kg","unavailable")).price)
    }
    @Test fun quantityLimit() {
        val c=Cart()
        c.add(milk.copy(qty=999))
        assertTrue(runCatching { c.add(milk) }.isFailure)
        assertEquals(999,c.count)
    }
    @Test fun changedPackAndAddress() {
        assertFalse(matches(2,2,false,true))
        assertFalse(matches(2,2,true,false))
        assertFalse(canBegin(0,true,false))
    }
    @Test fun saveWhileOccupied() {
        val scan=Scan(listOf("Milk"),"1 L","52.50",count=3)
        val c=Cart()
        repeat(2){ c.add(scan.choice("Milk")) }
        assertEquals(2,c.count)
        assertEquals(10500L,c.total)
        assertTrue(scan.blocked)
    }
    @Test fun transferBounds() {
        val list=listOf(milk.copy(qty=2),Item("Banana"))
        assertFalse(transferConflict(list,0,0))
        assertFalse(transferConflict(list,0,2))
        assertTrue(transferConflict(list,0,3))
        assertTrue(transferConflict(list,1,1))
        assertFalse(transferConflict(list,1,3))
        assertTrue(transferConflict(list,2,2))
        assertFalse(transferConflict(list,2,3))
        assertFalse(transferConflict(list,2,null))
    }
    @Test fun missingPackAndPrice() {
        val c=Cart()
        c.add(Scan().choice("Milk"))
        c.add(milk)
        assertTrue(c.partial)
        assertEquals(2,c.items.size)
    }
}
