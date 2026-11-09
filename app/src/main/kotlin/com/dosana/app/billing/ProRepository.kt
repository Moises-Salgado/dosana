package com.dosana.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.dosana.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Funciones de Dosana Pro. Lo demás es gratis para siempre. */
enum class ProFeature {
    /** Más de un perfil (modo cuidador). */
    CAREGIVER,

    /** Mediciones con gráficos y patrones de síntomas. */
    HEALTH_INSIGHTS,

    /** PDF del reporte con gráficos. */
    PDF_CHARTS,

    /** Respaldo cifrado con contraseña. */
    ENCRYPTED_BACKUP,

    /** Paletas de color adicionales. */
    PALETTES,
}

/** Estado de la compra que muestra la pantalla de planes. */
data class ProState(
    val isPro: Boolean = false,
    /** Precio localizado que entrega Google Play ("US$ 9,99"); null si Play no respondió. */
    val price: String? = null,
    val billingAvailable: Boolean = false,
)

/**
 * Compra única "Dosana Pro" con Google Play Billing. No necesita permiso de internet: la
 * comunicación pasa por la app Play Store. En depuración y en el APK para compartir todo queda desbloqueado.
 */
class ProRepository(context: Context, private val scope: CoroutineScope) : PurchasesUpdatedListener {
    private val _state = MutableStateFlow(ProState(isPro = UNLOCKED))
    val state: StateFlow<ProState> = _state.asStateFlow()

    private var productDetails: ProductDetails? = null

    private val client: BillingClient =
        BillingClient.newBuilder(context)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()

    fun has(feature: ProFeature): Boolean = _state.value.isPro || feature !in PRO_FEATURES

    fun start() {
        if (client.isReady) return
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    val ok = result.responseCode == BillingClient.BillingResponseCode.OK
                    _state.value = _state.value.copy(billingAvailable = ok)
                    if (ok) scope.launch { refresh() }
                }

                override fun onBillingServiceDisconnected() {
                    _state.value = _state.value.copy(billingAvailable = false)
                }
            },
        )
    }

    private suspend fun refresh() {
        val params =
            QueryProductDetailsParams.newBuilder()
                .setProductList(
                    listOf(
                        QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(PRODUCT_ID)
                            .setProductType(BillingClient.ProductType.INAPP)
                            .build(),
                    ),
                ).build()
        val details = client.queryProductDetails(params).productDetailsList?.firstOrNull()
        productDetails = details
        val purchases =
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build())
                .purchasesList
        handle(purchases)
        _state.value = _state.value.copy(price = details?.oneTimePurchaseOfferDetails?.formattedPrice)
    }

    /** Abre la hoja de compra de Google Play. Devuelve false si Play no está disponible. */
    fun purchase(activity: Activity): Boolean {
        val details = productDetails ?: return false
        val params =
            BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build()),
                ).build()
        return client.launchBillingFlow(activity, params).responseCode == BillingClient.BillingResponseCode.OK
    }

    fun restore() = scope.launch { if (client.isReady) refresh() else start() }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch { handle(purchases) }
        }
    }

    private suspend fun handle(purchases: List<Purchase>) {
        val owned = purchases.filter { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
        owned.filter { !it.isAcknowledged }.forEach { purchase ->
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
        }
        if (owned.isNotEmpty() || UNLOCKED) _state.value = _state.value.copy(isPro = true)
    }

    companion object {
        private val UNLOCKED = BuildConfig.DEBUG || BuildConfig.UNLOCK_PRO

        /** Producto de compra única que hay que crear en Play Console con este mismo id. */
        const val PRODUCT_ID = "dosana_pro"
        val PRO_FEATURES = ProFeature.entries.toSet()
    }
}
