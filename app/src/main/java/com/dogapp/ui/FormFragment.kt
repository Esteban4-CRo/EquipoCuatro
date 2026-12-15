package com.dogapp.ui

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.core.widget.doAfterTextChanged
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.dogapp.R
import com.dogapp.databinding.FragmentFormBinding
import com.dogapp.repository.CitaValidation
import com.dogapp.viewmodel.FormViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

abstract class FormFragment(private val editing: Boolean) : Fragment(R.layout.fragment_form) {
    private val model: FormViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = DataBindingUtil.bind<FragmentFormBinding>(view)!!
        val id = if (editing) requireArguments().getString("citaId").orEmpty() else ""
        b.lifecycleOwner = viewLifecycleOwner
        b.viewModel = model
        b.editing = editing
        b.citaId = id
        b.isBusy = model.busy.value
        b.isLoading = model.busy.value || model.loadingBreeds.value || model.loadingRecord.value
        b.showRetry = !model.loadingBreeds.value && model.breeds.value.isEmpty()
        b.onRetryClick =
            View.OnClickListener {
                model.loadBreeds()
                model.initialize(id)
            }
        b.toolbar.back.setOnClickListener { findNavController().popBackStack() }
        b.save.setIconResource(if (editing) R.drawable.ic_edit else R.drawable.ic_save)
        b.symptom.setAdapter(
            ArrayAdapter(
                requireContext(),
                android.R.layout.simple_list_item_1,
                CitaValidation.symptoms,
            )
        )
        fun fillNonTwoWay() {
            b.breed.setText(model.raza, false)
            b.symptom.setText(model.sintoma, false)
            model.updateCanSave()
        }
        fillNonTwoWay()
        b.breed.doAfterTextChanged {
            model.raza = it.toString()
            b.breedLayout.error = null
        }
        b.symptom.setOnItemClickListener { _, _, _, _ -> model.sintoma = b.symptom.text.toString() }
        model.initialize(id)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { model.ready.collect { if (it) fillNonTwoWay() } }
                launch {
                    model.breeds.collect { list ->
                        b.breed.setAdapter(
                            PrefixBreedAdapter(requireContext(), list.map { it.label })
                        )
                        b.showRetry = list.isEmpty() && !model.loadingBreeds.value
                    }
                }
                launch {
                    model.loadingBreeds.collect {
                        b.isLoading = it || model.busy.value || model.loadingRecord.value
                        b.showRetry = !it && model.breeds.value.isEmpty()
                    }
                }
                launch {
                    model.loadingRecord.collect {
                        b.isLoading = it || model.busy.value || model.loadingBreeds.value
                    }
                }
                launch {
                    model.busy.collect { busy ->
                        b.isBusy = busy
                        b.isLoading =
                            busy || model.loadingBreeds.value || model.loadingRecord.value
                        model.updateCanSave()
                    }
                }
                launch {
                    model.error.collect { error ->
                        if (error != null) {
                            Snackbar.make(view, error, Snackbar.LENGTH_LONG).show()
                            if (error.contains("raza válida")) b.breedLayout.error = error
                            model.error.value = null
                        }
                    }
                }
                launch {
                    model.completed.collect {
                        if (it) {
                            model.completed.value = false
                            findNavController().popBackStack(R.id.homeFragment, false)
                        }
                    }
                }
            }
        }
    }
}
