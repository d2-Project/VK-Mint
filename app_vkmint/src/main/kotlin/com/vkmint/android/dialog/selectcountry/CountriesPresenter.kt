package com.vkmint.android.dialog.selectcountry

import android.os.Bundle
import com.vkmint.android.domain.InteractorFactory
import com.vkmint.android.domain.interfaces.IDatabaseInteractor
import com.vkmint.android.fragment.base.RxSupportPresenter
import com.vkmint.android.model.database.Country
import com.vkmint.android.util.Utils
import com.vkmint.common.util.coroutines.CoroutinesUtils.fromIOToMain

class CountriesPresenter(private val accountId: Long, savedInstanceState: Bundle?) :
    RxSupportPresenter<ICountriesView>(savedInstanceState) {
    private val databaseInteractor: IDatabaseInteractor
    private val filtered: MutableList<Country>
    private var countries: List<Country>
    private var filter: String? = null
    private var loadingNow = false
    override fun onGuiCreated(viewHost: ICountriesView) {
        super.onGuiCreated(viewHost)
        viewHost.displayData(filtered)
        resolveLoadingView()
    }

    private fun setLoadingNow(loadingNow: Boolean) {
        this.loadingNow = loadingNow
        resolveLoadingView()
    }

    private fun resolveLoadingView() {
        view?.displayLoading(loadingNow)
    }

    private fun onDataReceived(countries: List<Country>) {
        setLoadingNow(false)
        this.countries = countries
        reFillFilteredData()
        view?.notifyDataSetChanged()
    }

    fun fireFilterEdit(text: CharSequence?) {
        if (text?.toString()?.trim() == filter) {
            return
        }
        filter = text?.toString()?.trim()
        reFillFilteredData()
        view?.notifyDataSetChanged()
    }

    private fun reFillFilteredData() {
        filtered.clear()
        val pFilter = filter
        if (pFilter.isNullOrEmpty()) {
            filtered.addAll(countries)
            return
        }
        val lowerFilter = pFilter.lowercase(Utils.appLocale)
        for (country in countries) {
            if (country.title?.lowercase(Utils.appLocale)?.contains(lowerFilter) == true) {
                filtered.add(country)
            }
        }
    }

    private fun onDataGetError(t: Throwable) {
        setLoadingNow(false)
        showError(t)
    }

    private fun requestData() {
        setLoadingNow(true)
        appendJob(
            databaseInteractor.getCountries(accountId, false)
                .fromIOToMain({ countries -> onDataReceived(countries) }) { t ->
                    onDataGetError(
                        t
                    )
                })
    }

    fun fireCountryClick(country: Country) {
        view?.returnSelection(country)
    }

    init {
        countries = ArrayList()
        filtered = ArrayList()
        databaseInteractor = InteractorFactory.database
        requestData()
    }
}