package cache

import org.eclipse.persistence.descriptors.ClassDescriptor
import org.eclipse.persistence.descriptors.DescriptorCustomizer
import org.eclipse.persistence.internal.identitymaps.CacheKey
import org.eclipse.persistence.internal.identitymaps.WeakIdentityMap
import org.eclipse.persistence.internal.sessions.AbstractSession

class CoordinateIdentityMap(
  size: Int,
  descriptor: ClassDescriptor,
  session: AbstractSession,
  isolated: Boolean
) : WeakIdentityMap(size, descriptor, session, isolated) {
  private val entries = (session.getProperty("lab.coordinates.cache") as CoordinateCache).entries

  class Customizer : DescriptorCustomizer {
    override fun customize(descriptor: ClassDescriptor) {
      descriptor.setIdentityMapClass(CoordinateIdentityMap::class.java)
    }
  }

  override fun createCacheKey(id: Any?, entity: Any?, version: Any?, loadedAt: Long): CacheKey =
    Entry(id, version, loadedAt, isIsolated).apply {
      if (entity != null) setObject(entity)
    }

  override fun remove(key: CacheKey?): Any? {
    val previous = super.remove(key)
    key?.setObject(null)
    return previous
  }

  private inner class Entry(id: Any?, version: Any?, loadedAt: Long, isolated: Boolean) :
    CacheKey(id, null, version, loadedAt, isolated) {
    private val slot: Any? = Any()

    override fun getObject(): Any? = slot?.let { entries.get(it) }

    override fun setObject(value: Any?) {
      val entrySlot = slot ?: return
      if (value == null) entries.remove(entrySlot)
      else entries.put(entrySlot, value)
    }
  }
}
