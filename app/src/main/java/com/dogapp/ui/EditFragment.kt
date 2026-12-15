package com.dogapp.ui

import dagger.hilt.android.AndroidEntryPoint

/** Shares validation with creation while preserving the existing turn and symptom. */
@AndroidEntryPoint
class EditFragment : FormFragment(true)
