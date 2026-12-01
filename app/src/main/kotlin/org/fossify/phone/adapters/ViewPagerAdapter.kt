package org.fossify.phone.adapters

import android.view.View
import android.view.ViewGroup
import androidx.viewpager.widget.PagerAdapter
import family.plenty.talk.TalkTab
import family.plenty.talk.home.HomeView
import org.fossify.messages.views.ConversationsView
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.fragments.MyViewPagerFragment

/** Plenty Talk's tabs: Home, Calls, Messages, Contacts (see [TalkTab]). */
class ViewPagerAdapter(val activity: SimpleActivity, private val tabs: List<TalkTab>) : PagerAdapter() {

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        val view = activity.layoutInflater.inflate(tabs[position].layout, container, false)
        container.addView(view)

        when (view) {
            is MyViewPagerFragment<*> -> view.setupFragment(activity)
            is HomeView -> view.setupView(activity)
            is ConversationsView -> view.setupView(activity)
        }

        return view
    }

    override fun destroyItem(container: ViewGroup, position: Int, item: Any) {
        container.removeView(item as View)
    }

    override fun getCount() = tabs.size

    override fun isViewFromObject(view: View, item: Any) = view == item
}
