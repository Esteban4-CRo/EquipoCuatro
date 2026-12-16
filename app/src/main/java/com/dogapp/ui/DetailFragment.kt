package com.dogapp.ui

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import coil.load
import com.dogapp.R
import com.dogapp.databinding.FragmentDetailBinding
import com.dogapp.viewmodel.CitasViewModel
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DetailFragment : Fragment(R.layout.fragment_detail) {
    private val model: CitasViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = DataBindingUtil.bind<FragmentDetailBinding>(view)!!
        val id = requireArguments().getString("citaId").orEmpty()
        b.lifecycleOwner = viewLifecycleOwner
        b.isLoading = true
        b.actionsEnabled = false
        b.toolbar.back.setOnClickListener { findNavController().popBackStack() }
        b.onDeleteClick = View.OnClickListener { model.delete(id) }
        b.onEditClick =
            View.OnClickListener {
                findNavController().navigate(R.id.detail_to_edit, bundleOf("citaId" to id))
            }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model.repository
                        .observe(id)
                        .catch { model.error.value = "No se pudo cargar la cita." }
                        .collect { cita ->
                            b.isLoading = false
                            if (cita == null) {
                                findNavController().popBackStack(R.id.homeFragment, false)
                                return@collect
                            }
                            b.cita = cita
                            b.photo.load(cita.imagenUrl) {
                                crossfade(true)
                                placeholder(R.drawable.dog_head)
                                error(R.drawable.dog_head)
                            }
                            b.actionsEnabled = !model.deleting.value
                        }
                }
                launch {
                    model.deleting.collect {
                        b.isLoading = it
                        b.actionsEnabled = !it
                    }
                }
                launch {
                    model.deleted.collect {
                        if (it && findNavController().currentDestination?.id == R.id.detailFragment)
                            findNavController().popBackStack(R.id.homeFragment, false)
                    }
                }
                launch {
                    model.error.collect {
                        it?.let { message ->
                            b.isLoading = false
                            Snackbar.make(view, message, Snackbar.LENGTH_LONG).show()
                            model.error.value = null
                        }
                    }
                }
            }
        }
    }
}
