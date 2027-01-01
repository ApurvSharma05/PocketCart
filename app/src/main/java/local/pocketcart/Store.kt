package local.pocketcart

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class Store(context:Context) {
    val prefs=context.getSharedPreferences("private_cart",Context.MODE_PRIVATE)
    var address:String
        get()=prefs.getString("address","").orEmpty()
        set(value){ prefs.edit().putString("address",value).remove("guide").remove("step").apply() }
    var step:Int
        get()=prefs.getInt("step",-1)
        set(value){ prefs.edit().putInt("step",value).apply() }
    val guide get()=step>=0
    fun read():Cart {
        val a=JSONArray(prefs.getString("items","[]"))
        return Cart(MutableList(a.length()){ i ->
            val o=a.getJSONObject(i)
            Item(o.getString("name"),o.getString("pack"),o.getInt("qty"),
                if(o.has("price")) o.getLong("price") else null,o.optString("id"),o.optString("link"))
        })
    }
    fun save(cart:Cart) {
        val a=JSONArray()
        cart.items.forEach { a.put(JSONObject().put("name",it.name).put("pack",it.pack)
            .put("qty",it.qty).put("price",it.price).put("id",it.id).put("link",it.link)) }
        prefs.edit().putString("items",a.toString()).putInt("count",cart.count).remove("guide").remove("step").apply()
    }
}
