package nl.drinkplas

import android.app.Application
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class Categorie(val label: String) {
    KOFFIE("Koffie"), THEE("Thee"), FRIS("Fris"), ZUIVEL("Zuivel"), SAPPEN("Sappen"), OVERIG("Water/overig")
}

enum class Vorm { KOPJE, MOK, GLAS, BLIKJE, FLES, PAK, WIJNGLAS, BIERGLAS, COCKTAIL }

enum class Soort(val label: String) { DRINKEN("Drinken"), PLASSEN("Plassen"), POEPEN("Poepen") }

val UITERLIJK = listOf("Hard", "Keutels", "Dik", "Normaal", "Zacht", "Dun", "Nat", "Slijmerig")

@Entity(tableName = "drank")
data class Drank(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val naam: String,
    /** Leeg betekent: vraag de hoeveelheid bij het invoeren. */
    val cl: Double?,
    val categorie: Categorie,
    val vorm: Vorm,
    val kleur: Int,
    /** Bestandsnaam in de interne map "fotos". */
    val foto: String? = null,
    val favoriet: Boolean = false,
)

@Entity(tableName = "periode")
data class Periode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val start: Long,
    val einde: Long? = null,
)

@Entity(
    tableName = "meting",
    foreignKeys = [ForeignKey(entity = Periode::class, parentColumns = ["id"], childColumns = ["periodeId"])],
    indices = [Index("periodeId"), Index("tijd")],
)
data class Meting(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodeId: Long,
    val tijd: Long,
    val soort: Soort,
    val cl: Double? = null,
    /** Alleen voor het plaatje en "meest gebruikt"; naam en cl staan in de meting zelf. */
    val drankId: Long? = null,
    val dranknaam: String? = null,
    val uiterlijk: String? = null,
    val bloed: Boolean? = null,
    val notitie: String? = null,
)

@Dao
interface AppDao {
    @Query("SELECT * FROM drank ORDER BY naam COLLATE NOCASE") fun dranken(): Flow<List<Drank>>
    @Query("SELECT * FROM periode ORDER BY start DESC, id DESC") fun periodes(): Flow<List<Periode>>
    @Query("SELECT * FROM meting ORDER BY tijd DESC, id DESC") fun metingen(): Flow<List<Meting>>
    @Query("SELECT * FROM periode WHERE einde IS NULL ORDER BY id DESC LIMIT 1") suspend fun actief(): Periode?

    @Upsert suspend fun bewaar(drank: Drank)
    @Delete suspend fun verwijder(drank: Drank)
    @Insert suspend fun voegToe(meting: Meting): Long
    @Update suspend fun wijzig(meting: Meting)
    @Query("DELETE FROM meting WHERE id = :id") suspend fun verwijderMeting(id: Long)
    @Insert suspend fun voegToe(periode: Periode): Long
    @Query("UPDATE periode SET einde = :nu WHERE einde IS NULL") suspend fun sluitPeriodes(nu: Long)

    /** Sluit de lopende periode (als die er is) en begint een nieuwe. Metingen blijven staan. */
    @Transaction
    suspend fun nieuwePeriode(nu: Long) {
        sluitPeriodes(nu)
        voegToe(Periode(start = nu))
    }
}

@Database(entities = [Drank::class, Periode::class, Meting::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao
}

class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val instellingen by lazy { getSharedPreferences("instellingen", MODE_PRIVATE) }

    /** Keuze van de gebruiker, en of Android meldingen toestaat. */
    val meldingAan by lazy { MutableStateFlow(instellingen.getBoolean("melding", true)) }
    val meldingMag by lazy { MutableStateFlow(Melding.toegestaan(this)) }

    /** Of we al eens uit onszelf om toestemming hebben gevraagd. */
    var meldingGevraagd
        get() = instellingen.getBoolean("gevraagd", false)
        set(v) = instellingen.edit().putBoolean("gevraagd", v).apply()

    override fun onCreate() {
        super.onCreate()
        Melding.maakKanaal(this)
        scope.launch { meldingStand.collect(::verwerk) }
    }

    fun zetMelding(aan: Boolean) {
        instellingen.edit().putBoolean("melding", aan).apply()
        meldingAan.value = aan
    }

    /** De lopende periode met totalen, of null als er geen melding hoort te staan. */
    private val meldingStand: Flow<Pair<Periode, Totaal>?> by lazy {
        combine(meldingAan, meldingMag, db.dao().periodes(), db.dao().metingen()) { aan, mag, periodes, metingen ->
            periodes.firstOrNull { it.einde == null }?.takeIf { aan && mag }
                ?.let { p -> p to metingen.filter { it.periodeId == p.id }.totaal() }
        }
    }

    private fun verwerk(stand: Pair<Periode, Totaal>?) =
        if (stand == null) Melding.stop(this) else Melding.toon(this, stand.first, stand.second)

    suspend fun werkMeldingBij() = verwerk(meldingStand.first())

    val db by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "drinkplas.db")
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    STANDAARD_DRANKEN.forEach {
                        db.execSQL(
                            "INSERT INTO drank (naam, cl, categorie, vorm, kleur, foto, favoriet) VALUES (?,?,?,?,?,NULL,?)",
                            arrayOf<Any?>(it.naam, it.cl, it.categorie.name, it.vorm.name, it.kleur, if (it.favoriet) 1 else 0),
                        )
                    }
                }
            })
            .build()
    }
}

private fun d(naam: String, cl: Double, cat: Categorie, vorm: Vorm, kleur: Long, favoriet: Boolean = false) =
    Drank(naam = naam, cl = cl, categorie = cat, vorm = vorm, kleur = kleur.toInt(), favoriet = favoriet)

val STANDAARD_DRANKEN = listOf(
    d("Koffie", 15.0, Categorie.KOFFIE, Vorm.KOPJE, 0xFF5D3A1F),
    d("Espresso", 4.0, Categorie.KOFFIE, Vorm.KOPJE, 0xFF2E1A0F),
    d("Cappuccino", 18.0, Categorie.KOFFIE, Vorm.KOPJE, 0xFFC49A6C),
    d("Latte macchiato", 25.0, Categorie.KOFFIE, Vorm.GLAS, 0xFFB98B5E),
    d("Glas thee", 25.0, Categorie.THEE, Vorm.GLAS, 0xFFC9772B, favoriet = true),
    d("Mok thee", 30.0, Categorie.THEE, Vorm.MOK, 0xFFC9772B),
    d("IJsthee", 33.0, Categorie.THEE, Vorm.BLIKJE, 0xFFE0A93B),
    d("Blikje cola", 33.0, Categorie.FRIS, Vorm.BLIKJE, 0xFFC62828, favoriet = true),
    d("Cola zero", 33.0, Categorie.FRIS, Vorm.BLIKJE, 0xFF37373D),
    d("Sinas", 33.0, Categorie.FRIS, Vorm.BLIKJE, 0xFFF57C00),
    d("Lemon-lime", 33.0, Categorie.FRIS, Vorm.BLIKJE, 0xFF43A047),
    d("Energiedrank", 25.0, Categorie.FRIS, Vorm.BLIKJE, 0xFF3F51B5),
    d("Melk", 20.0, Categorie.ZUIVEL, Vorm.GLAS, 0xFFF7F4EA),
    d("Karnemelk", 20.0, Categorie.ZUIVEL, Vorm.PAK, 0xFF7CB342),
    d("Chocomelk", 20.0, Categorie.ZUIVEL, Vorm.GLAS, 0xFF7B4A2B),
    d("Drinkyoghurt", 20.0, Categorie.ZUIVEL, Vorm.PAK, 0xFFEC6A9C),
    d("Sinaasappelsap", 20.0, Categorie.SAPPEN, Vorm.GLAS, 0xFFFFA000),
    d("Appelsap", 20.0, Categorie.SAPPEN, Vorm.PAK, 0xFFD4B21E),
    d("Tomatensap", 20.0, Categorie.SAPPEN, Vorm.GLAS, 0xFFD13B27),
    d("Smoothie", 30.0, Categorie.SAPPEN, Vorm.FLES, 0xFFB0307A, favoriet = true),
    d("Glas water", 20.0, Categorie.OVERIG, Vorm.GLAS, 0xFF7CC4F5),
    d("Flesje water", 50.0, Categorie.OVERIG, Vorm.FLES, 0xFF7CC4F5),
    d("Bouillon", 20.0, Categorie.OVERIG, Vorm.MOK, 0xFFD39A2C),
    d("Bier", 25.0, Categorie.OVERIG, Vorm.BIERGLAS, 0xFFF2B01E),
    d("Wijn", 12.5, Categorie.OVERIG, Vorm.WIJNGLAS, 0xFF8E1B3A),
    d("Cocktail", 20.0, Categorie.OVERIG, Vorm.COCKTAIL, 0xFFFF7043),
)
