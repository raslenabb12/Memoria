package com.youme.memoria


import android.Manifest
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.view.ViewGroup
import android.widget.AdapterView

import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commit
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import com.youme.memoria.Album.AlbumFragment
import com.youme.memoria.Gallery.GalleryFragement
import com.youme.memoria.onboarding.OnboardingPrefs
import com.youme.memoria.onboarding.SetupScreen
import com.youme.memoria.settings.SettingsFragment
import kotlinx.coroutines.launch


class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(
            AppCompatDelegate.MODE_NIGHT_YES
        )

        lifecycleScope.launch {
            OnboardingPrefs.isOnboardingDone(this@MainActivity).collect { done ->
                if (!done || !hasPhotoPermission()) {
                    navigateToOnboarding()
                }else{
                    setupScreen()
                }
            }
        }
        super.onCreate(savedInstanceState)

    }
    private fun setupScreen(){
        setContentView(R.layout.activity_main)
        setupPadding()
        setupBottomNav()
    }
    private fun navigateToOnboarding(){
        val intent = Intent(this@MainActivity,SetupScreen::class.java)
        intent.flags=Intent.FLAG_ACTIVITY_CLEAR_TASK or FLAG_ACTIVITY_NEW_TASK
        startActivity(intent)
    }

    private fun setupBottomNav(){
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigationView)


        val gallery = GalleryFragement()
        val settings = SettingsFragment()
        val album  = AlbumFragment()

        bottomNav.setOnItemSelectedListener { item->
            when(item.itemId){
                R.id.photos->{
                    replaceFrag(gallery)
                }
                R.id.settings->{
                    replaceFrag(settings)
                }
                R.id.album->{
                    replaceFrag(album)
                }
            }
            true
        }
    }
    private fun replaceFrag(frag: Fragment){
        supportFragmentManager.commit {
            replace(R.id.fragmentContainerView,frag)
        }
    }
    private fun hasPhotoPermission(): Boolean {
        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun setupPadding(){
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            val params = view.layoutParams as ViewGroup.MarginLayoutParams
            params.topMargin = systemBars.top
            view.layoutParams = params

            insets
        }
    }
}