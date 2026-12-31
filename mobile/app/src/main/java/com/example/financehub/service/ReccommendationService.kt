package com.example.financehub.service

import android.util.Log
import com.example.financehub.data.database.models.TagRef
import com.example.financehub.data.repository.ExpenseRepositoryInterface
import kotlinx.coroutines.flow.first

/**
 * Tag recommendations from a Hadamard-filtered random walk over the tag co-occurrence graph,
 * solved in closed form (approach_C in Analysis/Untitled.ipynb).
 *
 * Given the tags already confirmed on the expense and a newly entered tag, a candidate only
 * survives if it is well connected to the current node *and* to every confirmed tag. That is the
 * elementwise (Hadamard) product of their transition rows: a candidate related to one confirmed
 * tag only through a shared hub is multiplied by ~0 by the other confirmed rows and dies off.
 *
 * Rather than sampling the walk, the expected visit counts are solved exactly. Treating the alpha
 * restart as absorption, `Q = alpha * M'` is the transient-to-transient matrix of an absorbing
 * Markov chain, and the fundamental matrix `N = (I - Q)^-1` holds the expected visit counts. Only
 * the row for the starting tag is needed, so this is one linear solve per call instead of
 * thousands of simulated steps, and it returns the same ranking every time for the same data.
 */
class ReccommendationService(private val repository: ExpenseRepositoryInterface) {

    /**
     * @param newTagId the tag just entered - the walk starts here
     * @param confirmedTagIds tags already on the expense; they filter every step of the walk
     * @return candidate tags ranked by expected visit count, excluding [newTagId] and [confirmedTagIds]
     */
    suspend fun getTagReccomendations(
        newTagId: Int,
        confirmedTagIds: Set<Int> = emptySet()
    ): List<TagRef> {
        val tags = repository.getAllTagRefs().first()
        if (tags.isEmpty()) return emptyList()

        // Dense 0..n-1 indices. The graph is keyed by Room's autoincrement tagID, which goes
        // sparse as tags are deleted, so map rather than assuming tagID - 1 is a valid index.
        val indexOfTag = tags.mapIndexed { index, tagRef -> tagRef.tagID to index }.toMap()
        val numTags = tags.size

        val startNode = indexOfTag[newTagId] ?: run {
            Log.d(TAG, "Unknown tag id $newTagId, no recommendations")
            return emptyList()
        }
        val confirmedNodes = confirmedTagIds.mapNotNull { indexOfTag[it] }

        // P = D^-1 A: the row-normalized transition matrix over the (directed) co-occurrence edges
        val transitions = Array(numTags) { DoubleArray(numTags) }
        repository.getAllGraphEdges().first().forEach { edge ->
            val from = indexOfTag[edge.fromTagId]
            val to = indexOfTag[edge.toTagId]
            if (from != null && to != null) {
                transitions[from][to] = edge.weight.toDouble()
            }
        }
        transitions.forEach { row ->
            val rowSum = row.sum()
            if (rowSum > 0) {
                row.indices.forEach { column -> row[column] = row[column] / rowSum }
            }
        }

        // The confirmed tags' combined profile stays fixed for the whole walk
        val confirmedProfile = DoubleArray(numTags) { 1.0 }
        confirmedNodes.forEach { node ->
            confirmedProfile.indices.forEach { column ->
                confirmedProfile[column] *= transitions[node][column]
            }
        }
        if (confirmedProfile.all { it == 0.0 }) {
            // No candidate co-occurs with every confirmed tag at once
            Log.d(TAG, "Confirmed tags share no candidates, no recommendations")
            return emptyList()
        }

        val excluded = BooleanArray(numTags)
        excluded[startNode] = true
        confirmedNodes.forEach { excluded[it] = true }

        // M'[i] = normalize(P[i] * confirmedProfile), with the excluded columns zeroed out
        val filtered = Array(numTags) { row ->
            val vector = DoubleArray(numTags) { column ->
                if (excluded[column]) 0.0 else transitions[row][column] * confirmedProfile[column]
            }
            val total = vector.sum()
            if (total > 0) DoubleArray(numTags) { vector[it] / total } else vector
        }

        // x = e_start + x Q  =>  x (I - Q) = e_start, so solve the transposed system
        val system = Array(numTags) { row ->
            DoubleArray(numTags) { column ->
                val q = ALPHA * filtered[column][row]
                if (row == column) 1.0 - q else -q
            }
        }
        val target = DoubleArray(numTags)
        target[startNode] = 1.0

        val expectedVisits = solve(system, target)
        if (expectedVisits == null) {
            Log.d(TAG, "Expected visit counts are unsolvable for tag id $newTagId")
            return emptyList()
        }

        val recommendedTagRefs = tags
            .filter { tagRef ->
                val node = indexOfTag.getValue(tagRef.tagID)
                !excluded[node] && expectedVisits[node] > EPSILON
            }
            .sortedByDescending { expectedVisits[indexOfTag.getValue(it.tagID)] }

        Log.d(TAG, "Recommended tags for $newTagId given $confirmedTagIds: $recommendedTagRefs")
        return recommendedTagRefs
    }

    /**
     * Gaussian elimination with partial pivoting. Solves `a x = b` in place on copies.
     * @return the solution, or null if the matrix is singular
     */
    private fun solve(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val size = b.size
        val matrix = Array(size) { a[it].copyOf() }
        val vector = b.copyOf()

        for (pivot in 0 until size) {
            var maxRow = pivot
            for (row in pivot + 1 until size) {
                if (kotlin.math.abs(matrix[row][pivot]) > kotlin.math.abs(matrix[maxRow][pivot])) {
                    maxRow = row
                }
            }
            if (kotlin.math.abs(matrix[maxRow][pivot]) < SINGULAR_THRESHOLD) return null

            val swappedRow = matrix[pivot]
            matrix[pivot] = matrix[maxRow]
            matrix[maxRow] = swappedRow
            val swappedValue = vector[pivot]
            vector[pivot] = vector[maxRow]
            vector[maxRow] = swappedValue

            for (row in pivot + 1 until size) {
                val factor = matrix[row][pivot] / matrix[pivot][pivot]
                if (factor == 0.0) continue
                for (column in pivot until size) {
                    matrix[row][column] -= factor * matrix[pivot][column]
                }
                vector[row] -= factor * vector[pivot]
            }
        }

        val solution = DoubleArray(size)
        for (row in size - 1 downTo 0) {
            var sum = vector[row]
            for (column in row + 1 until size) {
                sum -= matrix[row][column] * solution[column]
            }
            solution[row] = sum / matrix[row][row]
        }
        return solution
    }

    companion object {
        private const val TAG = "ReccomendationService"

        /** Probability the walk takes another step rather than being absorbed */
        private const val ALPHA = 0.8

        /** Expected visit counts below this are treated as unreachable */
        private const val EPSILON = 1e-9
        private const val SINGULAR_THRESHOLD = 1e-12
    }
}
