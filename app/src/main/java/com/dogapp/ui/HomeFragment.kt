package com.dogapp.ui

import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.dogapp.R
import com.dogapp.databinding.FragmentHomeBinding
import com.dogapp.viewmodel.CitasViewModel
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeFragment : Fragment(R.layout.fragment_home) {
    private val model: CitasViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = DataBindingUtil.bind<FragmentHomeBinding>(view)!!
        b.lifecycleOwner = viewLifecycleOwner
        b.isLoading = true
        b.isEmpty = false
        b.countText = null
        b.onAddClick = View.OnClickListener { navigateIfCurrent(R.id.home_to_new) }
        val adapter = CitaAdapter { id ->
            navigateIfCurrent(R.id.home_to_detail, bundleOf("citaId" to id))
        }
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
        requireActivity()
            .onBackPressedDispatcher
            .addCallback(
                viewLifecycleOwner,
                object : OnBackPressedCallback(enabled = true) {
                    override fun handleOnBackPressed() {
                        requireActivity().moveTaskToBack(true)
                    }
                },
            )
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model.loading.collect { isLoading ->
                        b.isLoading = isLoading
                    }
                }
                launch {
                    model.citas.collect { list ->
                        b.isEmpty = list?.isEmpty() == true
                        b.countText =
                            if (list.isNullOrEmpty()) {
                                null
                            } else {
                                resources.getQuantityString(
                                    R.plurals.appointments,
                                    list.size,
                                    list.size,
                                )
                            }
                        adapter.submitList(list ?: emptyList())
                    }
                }
                launch {
                    model.error.collect { message ->
                        if (message != null) {
                            Snackbar.make(view, message, Snackbar.LENGTH_LONG)
                                .setAction(R.string.retry) { model.retry() }
                                .show()
                            model.clearError()
                        }
                    }
                }
            }
        }
    }

    private fun navigateIfCurrent(actionId: Int, args: Bundle? = null) {
        val navController = findNavController()
        if (navController.currentDestination?.id == R.id.homeFragment) {
            navController.navigate(actionId, args)
        }
    }
}
