package org.fossify.phone.adapters

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.viewpager.widget.PagerAdapter
import org.plentysoftware.talk.TalkTab
import org.fossify.phone.activities.MainActivity
import org.fossify.phone.fragments.MyViewPagerFragment

/** The tabs: Calls, Messages, Contacts (see [TalkTab]), each with its header (Needs you, pinned people) on top. */
class ViewPagerAdapter(val activity: MainActivity, private val tabs: List<TalkTab>) : PagerAdapter() {

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val tab = tabs[position]
        val page = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        activity.headerFor(tab)?.let { page.addView(it, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)) }
        val view = activity.layoutInflater.inflate(tab.layout, page, false)
        page.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        container.addView(page)

        when (view) {
            is MyViewPagerFragment<*> -> view.setupFragment(activity)
            else -> org.plentysoftware.talk.texting.Texting.setupTab(activity, view)
        }

        return page
    }

    override fun destroyItem(container: ViewGroup, position: Int, item: Any) {
        container.removeView(item as View)
    }

    override fun getCount() = tabs.size

    override fun isViewFromObject(view: View, item: Any) = view == item
}
