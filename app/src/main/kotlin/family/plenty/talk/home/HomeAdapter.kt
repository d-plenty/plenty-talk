package family.plenty.talk.home

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getBottomNavigationBackgroundColor
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getTextSize
import org.fossify.commons.helpers.SimpleContactsHelper
import org.fossify.commons.models.contacts.Contact
import org.fossify.phone.R
import org.fossify.phone.activities.SimpleActivity
import org.fossify.phone.databinding.TalkItemHomeGreetingBinding
import org.fossify.phone.databinding.TalkItemHomeLabelBinding
import org.fossify.phone.databinding.TalkItemHomePinBinding
import org.fossify.phone.databinding.TalkItemHomePinsBinding
import org.fossify.phone.databinding.TalkItemHomeRowBinding

class HomeAdapter(
    private val activity: SimpleActivity,
    private val itemClick: (HomeItem) -> Unit,
    private val buttonClick: (HomeItem) -> Unit,
    private val pinClick: (Contact) -> Unit,
    private val pinLongClick: (Contact, View) -> Unit,
    private val addPinClick: () -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var items = listOf<HomeItem>()
    private var textColor = activity.getProperTextColor()
    private var accent = activity.getProperPrimaryColor()
    private var cardColor = activity.getBottomNavigationBackgroundColor()
    private var missedColor = activity.resources.getColor(R.color.color_missed_call, activity.theme)
    private val contactsHelper = SimpleContactsHelper(activity)

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newItems: List<HomeItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateColors() {
        textColor = activity.getProperTextColor()
        accent = activity.getProperPrimaryColor()
        cardColor = activity.getBottomNavigationBackgroundColor()
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun getItemViewType(position: Int) = when (items[position]) {
        is HomeItem.Greeting -> TYPE_GREETING
        is HomeItem.Label -> TYPE_LABEL
        is HomeItem.Pins -> TYPE_PINS
        is HomeItem.Call, is HomeItem.Text, is HomeItem.Empty -> TYPE_ROW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_GREETING -> GreetingHolder(TalkItemHomeGreetingBinding.inflate(inflater, parent, false))
            TYPE_LABEL -> LabelHolder(TalkItemHomeLabelBinding.inflate(inflater, parent, false))
            TYPE_PINS -> PinsHolder(TalkItemHomePinsBinding.inflate(inflater, parent, false))
            else -> RowHolder(TalkItemHomeRowBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is GreetingHolder -> holder.bind(items[position] as HomeItem.Greeting)
            is LabelHolder -> holder.bind(items[position] as HomeItem.Label)
            is PinsHolder -> holder.bind(items[position] as HomeItem.Pins)
            is RowHolder -> holder.bind(items[position])
        }
    }

    private inner class GreetingHolder(val binding: TalkItemHomeGreetingBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeItem.Greeting) {
            binding.homeDate.text = item.date
            binding.homeDate.setTextColor(textColor)
            binding.homeGreeting.text = item.greeting
            binding.homeGreeting.setTextColor(textColor)
            binding.root.contentDescription = "${item.greeting}. ${item.date}"
        }
    }

    private inner class LabelHolder(val binding: TalkItemHomeLabelBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeItem.Label) {
            binding.homeLabel.text = item.text
            binding.homeLabel.setTextColor(textColor)
            binding.homeLabelAction.beVisibleIf(item.action != null)
            binding.homeLabelAction.text = item.action
            binding.homeLabelAction.setTextColor(accent)
        }
    }

    private inner class RowHolder(val binding: TalkItemHomeRowBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeItem) {
            val size = activity.getTextSize()
            binding.homeRow.backgroundTintList = ColorStateList.valueOf(cardColor)
            binding.homeRowTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
            binding.homeRowDetail.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * 0.85f)
            binding.homeRowTime.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * 0.75f)
            binding.homeRowTitle.setTextColor(textColor)
            binding.homeRowDetail.setTextColor(textColor)
            binding.homeRowTime.setTextColor(textColor)

            if (item is HomeItem.Empty) {
                binding.homeRowImage.beGone()
                binding.homeRowTitle.beGone()
                binding.homeRowTime.beGone()
                binding.homeRowButton.beGone()
                binding.homeRowDetail.text = item.text
                binding.homeRow.isClickable = false
                binding.homeRow.setOnClickListener(null)
                binding.homeRow.contentDescription = item.text
                return
            }

            binding.homeRowImage.beVisible()
            binding.homeRowTitle.beVisible()
            binding.homeRowTime.beVisible()

            val (title, detail, time, photo, needsYou, missed) = when (item) {
                is HomeItem.Call -> RowData(item.title, item.detail, item.time, item.call.photoUri, item.needsYou, item.call.type == android.provider.CallLog.Calls.MISSED_TYPE)
                is HomeItem.Text -> RowData(item.title, item.detail, item.time, item.conversation.photoUri, item.needsYou, false)
                else -> return
            }

            binding.homeRowTitle.text = title
            binding.homeRowDetail.text = detail
            binding.homeRowTime.text = time
            if (missed) {
                binding.homeRowTitle.setTextColor(missedColor)
            }
            contactsHelper.loadContactImage(photo, binding.homeRowImage, title)

            // "Needs you" rows show their action as a button instead of the time
            binding.homeRowTime.beVisibleIf(!needsYou)
            binding.homeRowButton.beVisibleIf(needsYou)
            if (needsYou) {
                binding.homeRowButton.setText(if (item is HomeItem.Call) R.string.talk_call_back else R.string.talk_reply)
                binding.homeRowButton.backgroundTintList = ColorStateList.valueOf(accent)
                binding.homeRowButton.setTextColor(accent.getContrastColor())
                binding.homeRowButton.setOnClickListener { buttonClick(item) }
            }

            binding.homeRow.isClickable = true
            binding.homeRow.setOnClickListener { itemClick(item) }
            binding.homeRow.contentDescription = listOf(title, detail, time).filter { it.isNotEmpty() }.joinToString(", ")
        }
    }

    private data class RowData(val title: String, val detail: String, val time: String, val photo: String, val needsYou: Boolean, val missed: Boolean)

    private inner class PinsHolder(val binding: TalkItemHomePinsBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HomeItem.Pins) {
            binding.homePins.backgroundTintList = ColorStateList.valueOf(cardColor)
            if (binding.homePins.layoutManager == null) {
                binding.homePins.layoutManager = GridLayoutManager(activity, PIN_COLUMNS)
            }
            binding.homePins.adapter = PinAdapter(item.contacts, item.canAdd)
        }
    }

    private inner class PinAdapter(val contacts: List<Contact>, val canAdd: Boolean) : RecyclerView.Adapter<PinHolder>() {
        override fun getItemCount() = contacts.size + if (canAdd) 1 else 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            PinHolder(TalkItemHomePinBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: PinHolder, position: Int) {
            holder.bind(contacts.getOrNull(position))
        }
    }

    private inner class PinHolder(val binding: TalkItemHomePinBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(contact: Contact?) {
            binding.homePinName.setTextColor(textColor)
            if (contact == null) {
                binding.homePinName.setText(R.string.talk_pin)
                binding.homePinImage.setImageResource(org.fossify.commons.R.drawable.ic_plus_vector)
                binding.homePinImage.setBackgroundResource(R.drawable.talk_pin_add_background)
                binding.homePinImage.imageTintList = ColorStateList.valueOf(textColor)
                binding.homePin.contentDescription = activity.getString(R.string.talk_pin_someone)
                binding.homePin.setOnClickListener { addPinClick() }
                binding.homePin.setOnLongClickListener(null)
                return
            }

            val name = contact.getNameToDisplay()
            binding.homePinName.text = contact.firstName.ifEmpty { name }
            binding.homePinImage.background = null
            binding.homePinImage.imageTintList = null
            contactsHelper.loadContactImage(contact.photoUri, binding.homePinImage, name)
            binding.homePin.contentDescription = name
            binding.homePin.setOnClickListener { pinClick(contact) }
            binding.homePin.setOnLongClickListener {
                pinLongClick(contact, it)
                true
            }
            ViewCompat.addAccessibilityAction(binding.homePin, activity.getString(R.string.talk_show_actions, name)) { view, _ ->
                pinLongClick(contact, view)
                true
            }
        }
    }

    companion object {
        private const val TYPE_GREETING = 0
        private const val TYPE_LABEL = 1
        private const val TYPE_PINS = 2
        private const val TYPE_ROW = 3
        private const val PIN_COLUMNS = 5
    }
}
