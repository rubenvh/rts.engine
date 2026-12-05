(ns rts.domain.terrain)

(def properties {:grass {:move-cost 1}
                 :forest {:move-cost 3}
                 :water {}})

(defn move-cost [terrain]
  (get-in properties [terrain :move-cost]))

(defn passable? [terrain]
  (some? (move-cost terrain)))

