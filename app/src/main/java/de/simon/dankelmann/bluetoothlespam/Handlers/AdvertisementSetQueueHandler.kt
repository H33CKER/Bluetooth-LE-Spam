package de.simon.dankelmann.bluetoothlespam.Handlers

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import de.simon.dankelmann.bluetoothlespam.AdvertisementSetGenerators.ContinuityActionModalAdvertisementSetGenerator
import de.simon.dankelmann.bluetoothlespam.AdvertisementSetGenerators.ContinuityIos17CrashAdvertisementSetGenerator
import de.simon.dankelmann.bluetoothlespam.AdvertisementSetGenerators.ContinuityNewAirtagPopUpAdvertisementSetGenerator
import de.simon.dankelmann.bluetoothlespam.AdvertisementSetGenerators.ContinuityNewDevicePopUpAdvertisementSetGenerator
import de.simon.dankelmann.bluetoothlespam.AdvertisementSetGenerators.ContinuityNotYourDevicePopUpAdvertisementSetGenerator
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementError
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementQueueMode
import de.simon.dankelmann.bluetoothlespam.Enums.AdvertisementSetType
import de.simon.dankelmann.bluetoothlespam.Helpers.QueueHandlerHelpers
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IAdvertisementServiceCallback
import de.simon.dankelmann.bluetoothlespam.Interfaces.Callbacks.IAdvertisementSetQueueHandlerCallback
import de.simon.dankelmann.bluetoothlespam.Interfaces.Services.IAdvertisementService
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSet
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSetCollection
import de.simon.dankelmann.bluetoothlespam.Models.AdvertisementSetList
import de.simon.dankelmann.bluetoothlespam.Services.AdvertisementForegroundService
import de.simon.dankelmann.bluetoothlespam.R
import kotlin.random.Random

/**
 * Handler that takes an advertisement set, and iterates over the set according to a given AdvertisementQueueMode.
 *
 * The job of this handler is to select the next set, and provide it to the IAdvertisementService.
 *
 * The UI code should drive the advertising via this handler (via start, stop, set advertisement set, set queue mode).
 * This handler takes care of starting and stopping services as appropriate.
 */
class AdvertisementSetQueueHandler(
    context: Context,
    adService: IAdvertisementService,
) : IAdvertisementServiceCallback {

    private var _logTag = "AdvertisementSetQueueHandler"

    private val _appContext: Context = context.applicationContext

    private var _advertisementService: IAdvertisementService = adService

    private var _advertisementQueueMode: AdvertisementQueueMode = AdvertisementQueueMode.ADVERTISEMENT_QUEUE_MODE_LINEAR
    private var _advertisementSetCollection: AdvertisementSetCollection =
        AdvertisementSetCollection()
    private var _intervalMillis: Long = QueueHandlerHelpers.getInterval(context)

    // Callbacks to listen to events of the underlying advertisement service
    private var _advertisementServiceCallbacks:MutableList<IAdvertisementServiceCallback> = mutableListOf()
    // Callbacks to listen to queue events
    private var _advertisementQueueHandlerCallbacks:MutableList<IAdvertisementSetQueueHandlerCallback> = mutableListOf()

    // Persists per-set selection across collection reloads/app restarts (selections are not stored in DB).
    private val _selectionPrefs by lazy {
        _appContext.getSharedPreferences("ad_selection_prefs", Context.MODE_PRIVATE)
    }
    private val _uncheckedIds: MutableSet<Int> by lazy {
        (_selectionPrefs.getStringSet("unchecked_ids", emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toMutableSet()
    }

    private var _active = false
    private var _currentAdvertisementSet: AdvertisementSet? = null
    private var _currentAdvertisementSetListIndex = 0
    private var _currentAdvertisementSetIndex = 0

    init {
        _advertisementService.addAdvertisementServiceCallback(this)
    }

    fun isActive(): Boolean {
        return _active
    }

    fun setAdvertisementQueueMode(advertisementQueueMode: AdvertisementQueueMode){
        _advertisementQueueMode = advertisementQueueMode
    }

    fun getAdvertisementQueueMode():AdvertisementQueueMode{
        return _advertisementQueueMode
    }

    fun setInterval(milliseconds: Long) {
        if (milliseconds > 0) {
            _intervalMillis = milliseconds
        }
    }

    fun setAdvertisementService(advertisementService: IAdvertisementService) {
        _advertisementService.removeAdvertisementServiceCallback(this)

        _advertisementService = advertisementService
        _advertisementService.addAdvertisementServiceCallback(this)
    }


    fun setSelectedAdvertisementSet(advertisementSetListIndex: Int, advertisementSetIndex: Int){
        val advertisementSet = _advertisementSetCollection.advertisementSetLists[advertisementSetListIndex].advertisementSets.get(advertisementSetIndex)
        _currentAdvertisementSetListIndex = advertisementSetListIndex
        _currentAdvertisementSetIndex = advertisementSetIndex
        _currentAdvertisementSet = advertisementSet
    }

    fun setAdvertisementSetCollection(advertisementSetCollection: AdvertisementSetCollection){
        val sameCollection = _advertisementSetCollection === advertisementSetCollection
        if(!sameCollection){
            _advertisementSetCollection = advertisementSetCollection
        }

        // Restore selection state (also covers the skeleton-then-fill pattern where the same
        // collection object is repopulated with fresh sets from the DB before being passed back).
        // Selections are not stored in the DB, so reloaded sets would otherwise default to checked.
        applyPersistedSelectionState(_advertisementSetCollection)

        // Reset indices
        _currentAdvertisementSet= null
        _currentAdvertisementSetListIndex = 0
        _currentAdvertisementSetIndex = 0

        // Callers must invoke this from the main thread (matches every existing call site) since
        // listeners (e.g. AdvertisementRoute) update Compose/LiveData state directly here.
        _advertisementQueueHandlerCallbacks.forEach {
            try {
                it.onAdvertisementSetCollectionChanged()
            } catch (e: Exception) {
                Log.e(_logTag, "Failed to call onAdvertisementSetCollectionChanged: ${e.message}")
            }
        }
    }

    private fun applyPersistedSelectionState(advertisementSetCollection: AdvertisementSetCollection) {
        if (_uncheckedIds.isEmpty()) return
        advertisementSetCollection.advertisementSetLists.forEach { list ->
            list.advertisementSets.forEach { set ->
                if (_uncheckedIds.contains(set.id)) {
                    set.isChecked = false
                }
            }
        }
    }

    private fun persistUncheckedIds() {
        _selectionPrefs.edit()
            .putStringSet("unchecked_ids", _uncheckedIds.map { it.toString() }.toSet())
            .apply()
    }

    fun setAdvertisementSetChecked(advertisementSet: AdvertisementSet, checked: Boolean) {
        advertisementSet.isChecked = checked
        if (checked) _uncheckedIds.remove(advertisementSet.id) else _uncheckedIds.add(advertisementSet.id)
        persistUncheckedIds()
    }

    fun setAdvertisementSetListChecked(advertisementSetList: AdvertisementSetList, checked: Boolean) {
        advertisementSetList.advertisementSets.forEach { set ->
            set.isChecked = checked
            if (checked) _uncheckedIds.remove(set.id) else _uncheckedIds.add(set.id)
        }
        persistUncheckedIds()
    }

    fun getAdvertisementSetCollection(): AdvertisementSetCollection{
        return _advertisementSetCollection
    }

    // Add / Remove AdvertisementSetCollections
    fun clearAdvertisementSetCollection(){
        _advertisementSetCollection.advertisementSetLists.clear()
    }
    fun addAdvertisementSetList(advertisementSetList: AdvertisementSetList){
        if(!_advertisementSetCollection.advertisementSetLists.contains(advertisementSetList)){
            _advertisementSetCollection.advertisementSetLists.add(advertisementSetList)
        }
    }

    fun removeAdvertisementSetList(advertisementSetList: AdvertisementSetList){
        if(_advertisementSetCollection.advertisementSetLists.contains(advertisementSetList)){
            _advertisementSetCollection.advertisementSetLists.remove(advertisementSetList)
        }
    }

    // Add / Remove Callbacks
    fun addAdvertisementServiceCallback(callback: IAdvertisementServiceCallback){
        if(!_advertisementServiceCallbacks.contains(callback)){
            _advertisementServiceCallbacks.add(callback)
        }
    }
    fun removeAdvertisementServiceCallback(callback: IAdvertisementServiceCallback){
        if(_advertisementServiceCallbacks.contains(callback)){
            _advertisementServiceCallbacks.remove(callback)
        }
    }

    fun addAdvertisementQueueHandlerCallback(callback: IAdvertisementSetQueueHandlerCallback){
        if(!_advertisementQueueHandlerCallbacks.contains(callback)){
            _advertisementQueueHandlerCallbacks.add(callback)
        }
    }
    fun removeAdvertisementQueueHandlerCallback(callback: IAdvertisementSetQueueHandlerCallback){
        if(_advertisementQueueHandlerCallbacks.contains(callback)){
            _advertisementQueueHandlerCallbacks.remove(callback)
        }
    }

    fun hasCheckedItems(): Boolean {
        // Check if any advertisement set is checked
        for (list in _advertisementSetCollection.advertisementSetLists) {
            for (set in list.advertisementSets) {
                if (set.isChecked) {
                    return true
                }
            }
        }
        return false
    }

    fun toggle(context: Context) {
        if (_active) {
            deactivate(context)
        } else {
            activate(context)
        }
    }

    fun activate(context: Context) {
        if (_active) {
            return
        }

        // Cannot activate anything if nothing is selected
        if (!hasCheckedItems()) {
            Toast.makeText(context, R.string.toast_no_items_selected, Toast.LENGTH_SHORT).show()
            return
        }

        _active = true
        AdvertisementForegroundService.startService(context)
        _advertisementQueueHandlerCallbacks.forEach { it ->
            try {
                it.onQueueHandlerActivated()
            } catch (e: Exception) {
                Log.e(_logTag, "Failed to call onQueueHandlerActivated: ${e.message}")
            }
        }
        advertiseNextAdvertisementSet()
    }

    fun deactivate(context: Context, stopService: Boolean = false) {
        _active = false
        _currentAdvertisementSet = null

        _advertisementService.stopAdvertisement()

        if (stopService) {
            Log.d(_logTag, "Stopping Foreground Service")
            AdvertisementForegroundService.stopService(context)
        }

        _advertisementQueueHandlerCallbacks.forEach { it ->
            try {
                it.onQueueHandlerDeactivated()
            } catch (e: Exception) {
                Log.e(_logTag, "Failed to call onQueueHandlerDeactivated: ${e.message}")
            }
        }
    }

    private fun advertiseNextAdvertisementSet() {
        if (!_active) return

        selectNextAdvertisementSet()

        val nextSet = _currentAdvertisementSet
        if (nextSet == null) {
            // Everything was unchecked while advertising. Stop instead of retrying forever
            // (previously this bounced between onAdvertisementSucceeded and
            // advertiseNextAdvertisementSet until the stack overflowed).
            Log.d(_logTag, "No checked advertisement sets left, stopping.")
            Toast.makeText(_appContext, R.string.toast_no_items_selected, Toast.LENGTH_SHORT).show()
            deactivate(_appContext, stopService = true)
            return
        }

        if (nextSet.isChecked) {
            val preparedSet = prepareAdvertisementSet(nextSet)
            _advertisementService.startAdvertisement(preparedSet)
        } else {
            // Should not happen (selectNextAdvertisementSet only returns checked sets), but
            // stop rather than recurse so a stale selection can never spin the queue.
            Log.d(_logTag, "Selected advertisement set is not checked, stopping: ${nextSet.title}")
            deactivate(_appContext, stopService = true)
        }
    }

    private fun prepareAdvertisementSet(advertisementSet: AdvertisementSet): AdvertisementSet {
        return when (advertisementSet.type) {
            AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NEW_DEVICE -> ContinuityNewDevicePopUpAdvertisementSetGenerator.prepareAdvertisementSet(advertisementSet)
            AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NEW_AIRTAG -> ContinuityNewAirtagPopUpAdvertisementSetGenerator.prepareAdvertisementSet(advertisementSet)
            AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_NOT_YOUR_DEVICE -> ContinuityNotYourDevicePopUpAdvertisementSetGenerator.prepareAdvertisementSet(advertisementSet)
            AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_ACTION_MODALS -> ContinuityActionModalAdvertisementSetGenerator.prepareAdvertisementSet(advertisementSet)
            AdvertisementSetType.ADVERTISEMENT_TYPE_CONTINUITY_IOS_17_CRASH -> ContinuityIos17CrashAdvertisementSetGenerator.prepareAdvertisementSet(advertisementSet)
            else -> advertisementSet
        }
    }

    /**
     * Select the AdvertisementSet that should be advertised next.
     *
     * Precondition: at least one set is checked by the user.
     * The case of nothing being checked should be handled earlier.
     * If nothing is checked, this function will do nothing.
     */
    private fun selectNextAdvertisementSet() {
        // Explicit returns are used for clarity

        // Nothing selected: clear the current set so the queue stops instead of advertising
        // a stale (now unchecked) entry.
        if (!hasCheckedItems()) {
            _currentAdvertisementSet = null
            return
        }

        when (_advertisementQueueMode) {
            AdvertisementQueueMode.ADVERTISEMENT_QUEUE_MODE_LINEAR -> {
                val lists = _advertisementSetCollection.advertisementSetLists
                if (lists.isEmpty()) {
                    _currentAdvertisementSet = null
                    return
                }

                // If no AdvertisementSet is currently selected, make sure to start at the beginning
                if (_currentAdvertisementSet == null) {
                    _currentAdvertisementSetListIndex = 0
                    _currentAdvertisementSetIndex = 0
                }

                // The collection can change (or be cleared) while advertising is running.
                if (_currentAdvertisementSetListIndex !in lists.indices) {
                    _currentAdvertisementSetListIndex = 0
                    _currentAdvertisementSetIndex = -1
                }

                val selectedList = lists[_currentAdvertisementSetListIndex]
                if (_currentAdvertisementSetIndex !in selectedList.advertisementSets.indices) {
                    _currentAdvertisementSetIndex = -1
                }
                Log.d(
                    _logTag,
                    "List: ${selectedList.title}, SETS: ${selectedList.advertisementSets.count()}, CurrentIndex: $_currentAdvertisementSetIndex"
                )

                // Find the next checked item in the current list
                for (i in (_currentAdvertisementSetIndex + 1) until selectedList.advertisementSets.size) {
                    if (selectedList.advertisementSets[i].isChecked) {
                        // _currentAdvertisementSetListIndex is unchanged
                        _currentAdvertisementSetIndex = i
                        _currentAdvertisementSet = selectedList.advertisementSets[i]
                        return
                    }
                }

                // If we didn't find a checked item in the current list, move to the next list
                // Find the next list with checked items
                val startListIndex = _currentAdvertisementSetListIndex
                val numberOfLists = lists.size

                // Loop through lists starting from the next one
                for (listOffset in 1..numberOfLists) {
                    val listIndex = (startListIndex + listOffset) % numberOfLists
                    val list = lists[listIndex]

                    // Find the first checked item in this list
                    val firstCheckedIndex = list.advertisementSets.indexOfFirst { it.isChecked }
                    if (firstCheckedIndex >= 0) {
                        _currentAdvertisementSetListIndex = listIndex
                        _currentAdvertisementSetIndex = firstCheckedIndex
                        _currentAdvertisementSet = list.advertisementSets[firstCheckedIndex]
                        return
                    }
                }

                // No checked set found in any list (e.g. unchecked concurrently).
                _currentAdvertisementSet = null
                return
            }

            AdvertisementQueueMode.ADVERTISEMENT_QUEUE_MODE_RANDOM -> {
                // Create a list of all checked advertisement sets across all lists
                // TODO: Cache this, don't recompute it all the time?
                val checkedSets = mutableListOf<Triple<Int, Int, AdvertisementSet>>()

                _advertisementSetCollection.advertisementSetLists.forEachIndexed { listIndex, list ->
                    list.advertisementSets.forEachIndexed { setIndex, set ->
                        if (set.isChecked) {
                            checkedSets.add(Triple(listIndex, setIndex, set))
                        }
                    }
                }

                // If we have checked items, randomly select one of them
                if (checkedSets.isNotEmpty()) {
                    val randomIndex = Random.nextInt(checkedSets.size)
                    val selected = checkedSets[randomIndex]
                    _currentAdvertisementSetListIndex = selected.first
                    _currentAdvertisementSetIndex = selected.second
                    _currentAdvertisementSet = selected.third
                } else {
                    // If no checked items, clear the stale selection so the queue stops.
                    _currentAdvertisementSet = null
                }
            }
        }
    }

    private fun onAdvertisementSucceeded() {
        _advertisementService.stopAdvertisement()

        if (_advertisementService.isLegacyService()) {
            advertiseNextAdvertisementSet()
        } else {
            // Wait for the Stop Advertising Callback
        }
    }

    private fun onAdvertisementFailed() {
        Log.d(_logTag, "Advertisement failed, trying again")
        onAdvertisementSucceeded()
    }

    private fun runLocalCallback(success:Boolean){
        Handler(Looper.getMainLooper()).postDelayed(object : Runnable {
            override fun run() {
                if(success){
                    onAdvertisementSucceeded()
                } else {
                    onAdvertisementFailed()
                }
            }
        }, _intervalMillis)
    }

    // Callback Implementation, just pass to own Listeners
    override fun onAdvertisementSetStart(advertisementSet: AdvertisementSet?) {
        _advertisementServiceCallbacks.map {
            try {
                it.onAdvertisementSetStart(advertisementSet)
            } catch (e:Exception){
                Log.e(_logTag, "Error in: onAdvertisementSetStart ${e.message}")
            }
        }
    }

    override fun onAdvertisementSetStop(advertisementSet: AdvertisementSet?) {
        _advertisementServiceCallbacks.map {
            try {
                it.onAdvertisementSetStop(advertisementSet)
            } catch (e:Exception){
                Log.e(_logTag, "Error in: onAdvertisementSetStop ${e.message}")
            }
        }

        if (!_advertisementService.isLegacyService()) {
            advertiseNextAdvertisementSet()
        }
    }

    override fun onAdvertisementSetSucceeded(advertisementSet: AdvertisementSet?) {
        runLocalCallback(true)
        _advertisementServiceCallbacks.map {
            try {
                it.onAdvertisementSetSucceeded(advertisementSet)
            } catch (e:Exception){
                Log.e(_logTag, "Error in: onAdvertisementSetSucceeded ${e.message}")
            }
        }
    }

    override fun onAdvertisementSetFailed(advertisementSet: AdvertisementSet?, advertisementError: AdvertisementError) {
        runLocalCallback(false)
        _advertisementServiceCallbacks.map {
            try {
                it.onAdvertisementSetFailed(advertisementSet, advertisementError)
            } catch (e:Exception){
                Log.e(_logTag, "Error in: onAdvertisementSetFailed ${e.message}")
            }
        }
    }
}