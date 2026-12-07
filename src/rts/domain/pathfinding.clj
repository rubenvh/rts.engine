(ns rts.domain.pathfinding
  (:require
   [rts.domain.grid :refer [in-bounds? neighbours-of]]))

(defn find-path [grid passable start-node goal]
  ; TODO: this is simple Dijkstra breadth-first => finds shortest path in number of steps, 
  ;       but disregarding terrain costs. We should replace it with A* at some point
  (loop [queue (conj clojure.lang.PersistentQueue/EMPTY start-node)
         visited #{start-node}
         parents {start-node nil}]
    (if (empty? queue)
      nil  ; goal unreachable
      (let [node (peek queue)
            rest-queue (pop queue)
            neighbours (->> (neighbours-of node)
                            (filter #(in-bounds? % (:width grid) (:height grid)))
                            (filter #(not (contains? visited %)))
                            (filter #(passable %)))]
        (if (= node goal)
          (loop [node goal
                 path []]
            (if (nil? node)
              (reverse path)
              (recur (parents node) (conj path node))))
          (recur
           (reduce conj rest-queue neighbours)
           (into visited neighbours)
           (into parents (map #(vector % node) neighbours))))))))