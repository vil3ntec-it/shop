import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

// Executed by Gradle on the build host. Only the validated public key goes into the app.
extra["requireLicensePin"] = { value: String ->
  val valid = runCatching {
    val ec = KeyFactory.getInstance("EC").generatePublic(
      X509EncodedKeySpec(Base64.getDecoder().decode(value))
    ) as ECPublicKey
    val required = AlgorithmParameters.getInstance("EC").apply {
      init(ECGenParameterSpec("secp256r1"))
    }.getParameterSpec(ECParameterSpec::class.java)
    ec.params.curve == required.curve && ec.params.generator == required.generator &&
      ec.params.order == required.order && ec.params.cofactor == required.cofactor
  }.getOrDefault(false)
  require(valid) { "Daily Shop requires a P-256 SPKI public license key for distribution." }
}
