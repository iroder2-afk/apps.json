package com.example.apkinstaller.ui

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.apkinstaller.R
import com.example.apkinstaller.databinding.ActivityMainBinding
import com.example.apkinstaller.model.AppItem
import com.example.apkinstaller.network.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: AppAdapter
    private val apiClient = ApiClient(SERVER_URL)
    private var downloadId: Long? = null

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (downloadId == id) {
                downloadId = null
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val uri = manager.getUriForDownloadedFile(id)
                if (uri != null) {
                    promptInstall(uri)
                } else {
                    Toast.makeText(this@MainActivity, R.string.fetch_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = AppAdapter { item ->
            if (canInstallPackages()) {
                startDownload(item)
            } else {
                requestInstallPermission()
            }
        }

        binding.appList.layoutManager = LinearLayoutManager(this)
        binding.appList.adapter = adapter
        binding.retryButton.setOnClickListener { loadApps() }

        registerReceiver(downloadReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        loadApps()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(downloadReceiver)
    }

    private fun loadApps() {
        showLoading(true)
        binding.errorPanel.visibility = View.GONE
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { apiClient.fetchApps() }
            }.onSuccess { items ->
                adapter.submitList(items)
                showLoading(false)
            }.onFailure {
                showLoading(false)
                binding.errorPanel.visibility = View.VISIBLE
            }
        }
    }

    private fun showLoading(isLoading: Boolean) {
        binding.loadingProgress.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private fun startDownload(item: AppItem) {
        val request = DownloadManager.Request(Uri.parse(item.apkUrl))
            .setTitle(item.name)
            .setDescription(getString(R.string.installing))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

        val destination = File(getExternalFilesDir(DOWNLOADS_DIR), "${item.name}.apk")
        request.setDestinationUri(Uri.fromFile(destination))

        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        downloadId = manager.enqueue(request)
        Toast.makeText(this, R.string.installing, Toast.LENGTH_SHORT).show()
    }

    private fun promptInstall(uri: Uri) {
        val fileUri = if (uri.scheme == "file") {
            val file = File(uri.path ?: return)
            FileProvider.getUriForFile(this, FILE_PROVIDER_AUTHORITY, file)
        } else {
            uri
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(fileUri, APK_MIME)
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }

    private fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun requestInstallPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                .setData(Uri.parse("package:$packageName"))
            startActivity(intent)
        } else {
            Toast.makeText(this, R.string.open_settings, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val SERVER_URL = "https://your-server.example.com/apps.json"
        private const val DOWNLOADS_DIR = "Download"
        private const val APK_MIME = "application/vnd.android.package-archive"
        private const val FILE_PROVIDER_AUTHORITY = "com.example.apkinstaller.fileprovider"
    }
}
